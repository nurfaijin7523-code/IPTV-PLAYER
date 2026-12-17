package com.nurfa.iptvplayer

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nurfa.iptvplayer.ui.AppSection
import com.nurfa.iptvplayer.ui.MainViewModel
import com.nurfa.iptvplayer.ui.components.ChannelListPanel
import com.nurfa.iptvplayer.ui.components.GithubDownloadDialog
import com.nurfa.iptvplayer.ui.components.MixManagerDialog
import com.nurfa.iptvplayer.ui.components.MixPickerDialog
import com.nurfa.iptvplayer.ui.components.PlayerViewport
import com.nurfa.iptvplayer.ui.screens.DashboardScreen
import com.nurfa.iptvplayer.ui.screens.PlaylistManagerScreen
import com.nurfa.iptvplayer.ui.screens.SettingsScreen
import com.nurfa.iptvplayer.ui.theme.DeepNavyBg
import com.nurfa.iptvplayer.ui.theme.NurfaIptvTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var touchModeClearedOnce = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        val pm = packageManager
        val isTvDevice = uiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature("android.hardware.type.television") ||
            !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val isFullscreen by viewModel.isFullscreen.collectAsState()

            LaunchedEffect(isFullscreen, isTvDevice) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isFullscreen || isTvDevice) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            NurfaIptvTheme(accentTheme = settings.accentTheme) {
                NurfaMainApp(
                    viewModel = viewModel,
                    isTvDevice = isTvDevice,
                    onExitApp = {
                        runCatching { viewModel.exoPlayer.stop() }
                        finishAndRemoveTask()
                    }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        runCatching {
            if (!isChangingConfigurations) {
                viewModel.exoPlayer.pause()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !touchModeClearedOnce && window.decorView.isInTouchMode) {
            touchModeClearedOnce = true
            window.decorView.requestFocusFromTouch()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!touchModeClearedOnce && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER -> {
                    if (window.decorView.isInTouchMode) {
                        touchModeClearedOnce = true
                        window.decorView.requestFocusFromTouch()
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun NurfaMainApp(
    viewModel: MainViewModel,
    isTvDevice: Boolean,
    onExitApp: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || isTvDevice

    val settings by viewModel.settings.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val activePlaylist by viewModel.activePlaylist.collectAsState()
    val filteredChannels by viewModel.filteredChannels.collectAsState()
    val favoriteChannels by viewModel.favoriteChannels.collectAsState()
    val recentlyWatched by viewModel.recentlyWatched.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val isAllPlaylistsMode by viewModel.isAllPlaylistsMode.collectAsState()
    val playlistNameMap by viewModel.playlistNameMap.collectAsState()
    val currentSection by viewModel.currentSection.collectAsState()
    val isFullscreen by viewModel.isFullscreen.collectAsState()
    val isChannelPanelVisible by viewModel.isChannelPanelVisible.collectAsState()
    val showPlayerOsd by viewModel.showPlayerOsd.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val mixCategories by viewModel.mixCategories.collectAsState()
    val mixItems by viewModel.mixItems.collectAsState()
    val selectedMixCategoryId by viewModel.selectedMixCategoryId.collectAsState()
    val mixPickerChannel by viewModel.mixPickerChannel.collectAsState()
    val showMixManager by viewModel.showMixManager.collectAsState()
    val githubState by viewModel.githubState.collectAsState()

    val listFocusRequester = remember { FocusRequester() }
    val playerFocusRequester = remember { FocusRequester() }
    val topNavLiveFocusRequester = remember { FocusRequester() }
    var showExitDialog by remember { mutableStateOf(false) }

    // ---- Pengaman fokus remote (anti hang / stagnan di Setbox) ----------------------------
    // Pada layar TV, bila elemen yang sedang fokus hilang dari layar (channel dihapus dari MY MIX,
    // dialog tertutup, layar berganti, dsb.) maka tidak ada lagi yang menerima tombol remote dan
    // aplikasi tampak "hang". Pengaman ini mendeteksi kondisi tersebut lalu mengembalikan fokus.
    val focusManager = LocalFocusManager.current
    val windowInfo = LocalWindowInfo.current
    var rootHasFocus by remember { mutableStateOf(true) }
    val overlayOpen by rememberUpdatedState(
        showExitDialog || mixPickerChannel != null || showMixManager || githubState.isOpen
    )
    val restoreFocus by rememberUpdatedState<() -> Unit> {
        val targets: List<FocusRequester> = when {
            currentSection != AppSection.LIVE_TV -> listOf(topNavLiveFocusRequester)
            isFullscreen && !isChannelPanelVisible -> listOf(playerFocusRequester, listFocusRequester)
            else -> listOf(listFocusRequester, playerFocusRequester, topNavLiveFocusRequester)
        }
        var restored = false
        for (t in targets) {
            if (runCatching { t.requestFocus() }.isSuccess) {
                restored = true
                break
            }
        }
        if (!restored) runCatching { focusManager.moveFocus(FocusDirection.Next) }
    }

    if (isTvDevice) {
        LaunchedEffect(Unit) {
            snapshotFlow { !rootHasFocus && windowInfo.isWindowFocused && !overlayOpen }
                .distinctUntilChanged()
                .collectLatest { focusLost ->
                    if (focusLost) {
                        while (true) {
                            delay(450)
                            restoreFocus()
                        }
                    }
                }
        }
    }

    // Request focus ONLY when switching sections or toggling fullscreen/drawer visibility
    LaunchedEffect(currentSection, isFullscreen, isChannelPanelVisible) {
        if (currentSection != AppSection.LIVE_TV) return@LaunchedEffect
        kotlinx.coroutines.delay(20)
        if (isFullscreen) {
            if (isChannelPanelVisible) {
                runCatching { listFocusRequester.requestFocus() }
            } else {
                runCatching { playerFocusRequester.requestFocus() }
            }
        } else if (filteredChannels.isNotEmpty()) {
            runCatching { listFocusRequester.requestFocus() }
        } else {
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = true) {
        when {
            isFullscreen && isChannelPanelVisible -> {
                viewModel.focusVideoPlayer()
                runCatching { playerFocusRequester.requestFocus() }
            }
            isFullscreen -> viewModel.exitFullscreen()
            currentSection != AppSection.LIVE_TV -> viewModel.selectSection(AppSection.LIVE_TV)
            else -> showExitDialog = true
        }
    }

    Scaffold(
        modifier = Modifier.onFocusChanged { rootHasFocus = it.hasFocus },
        containerColor = DeepNavyBg,
        bottomBar = {
            if (!isLandscape && !isFullscreen) {
                NavigationBar(
                    containerColor = Color(0xF00B1120),
                    contentColor = Color.White
                ) {
                    NavigationBarItem(
                        selected = currentSection == AppSection.LIVE_TV,
                        onClick = { viewModel.selectSection(AppSection.LIVE_TV) },
                        icon = { Icon(Icons.Default.LiveTv, contentDescription = "Live TV") },
                        label = { Text("Live TV") }
                    )
                    NavigationBarItem(
                        selected = currentSection == AppSection.DASHBOARD,
                        onClick = { viewModel.selectSection(AppSection.DASHBOARD) },
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = "Home") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = currentSection == AppSection.PLAYLISTS,
                        onClick = { viewModel.selectSection(AppSection.PLAYLISTS) },
                        icon = { Icon(Icons.Default.PlaylistPlay, contentDescription = "Playlists") },
                        label = { Text("Playlists") }
                    )
                    NavigationBarItem(
                        selected = currentSection == AppSection.SETTINGS,
                        onClick = { viewModel.selectSection(AppSection.SETTINGS) },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isFullscreen) PaddingValues(0.dp) else innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (isLandscape && !isFullscreen) {
                    TopGlassNavBar(
                        subtitleText = if (isAllPlaylistsMode)
                            "Semua Playlist (${playlists.size} PL • ${filteredChannels.size} ch)"
                        else
                            "${activePlaylist?.name ?: "Belum Ada Playlist"} (${activePlaylist?.channelCount ?: 0} ch)",
                        currentSection = currentSection,
                        firstTabFocusRequester = topNavLiveFocusRequester,
                        onSelectSection = viewModel::selectSection
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (currentSection) {
                        AppSection.LIVE_TV -> {
                            if (isFullscreen) {
                                // Fullscreen: saat daftar channel dibuka (tombol Kiri), gambar ikut
                                // menyesuaikan di sisi kanan daftar, bukan tertimpa di bawahnya.
                                Row(modifier = Modifier.fillMaxSize()) {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = isChannelPanelVisible,
                                        enter = expandHorizontally(
                                            animationSpec = tween(140),
                                            expandFrom = Alignment.Start
                                        ) + fadeIn(tween(120)),
                                        exit = shrinkHorizontally(
                                            animationSpec = tween(120),
                                            shrinkTowards = Alignment.Start
                                        ) + fadeOut(tween(100))
                                    ) {
                                        ChannelListPanel(
                                            channels = filteredChannels,
                                            categories = categories,
                                            selectedCategory = selectedCategory,
                                            searchQuery = searchQuery,
                                            sortOrder = sortOrder,
                                            playingChannelId = playerState.currentChannel?.id,
                                            listFocusRequester = listFocusRequester,
                                            playlistCount = playlists.size,
                                            isAllPlaylistsMode = isAllPlaylistsMode,
                                            playlistNameMap = playlistNameMap,
                                            onToggleAllPlaylistsMode = viewModel::toggleAllPlaylistsMode,
                                            onSelectCategory = viewModel::selectCategory,
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onToggleSort = viewModel::toggleSortOrder,
                                            onChannelOkClick = viewModel::onChannelOkAction,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            mixCategories = mixCategories,
                                            selectedMixCategoryId = selectedMixCategoryId,
                                            onSelectMixCategory = viewModel::selectMixCategory,
                                            onManageMixCategories = viewModel::openMixManager,
                                            onOpenMixPicker = viewModel::openMixPicker,
                                            onRightKeyToPlayer = {
                                                viewModel.focusVideoPlayer()
                                                runCatching { playerFocusRequester.requestFocus() }
                                            },
                                            onOpenPlaylists = {
                                                viewModel.exitFullscreen()
                                                viewModel.selectSection(AppSection.PLAYLISTS)
                                            },
                                            onOpenMenu = {
                                                viewModel.exitFullscreen()
                                            },
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .width((configuration.screenWidthDp * 0.35f).dp)
                                                .padding(12.dp)
                                        )
                                    }

                                    PlayerViewport(
                                        exoPlayer = viewModel.exoPlayer,
                                        playerState = playerState,
                                        aspectMode = settings.aspectMode,
                                        isFullscreen = true,
                                        showOsd = showPlayerOsd,
                                        playerFocusRequester = playerFocusRequester,
                                        onSingleTapOrOk = viewModel::revealOsdTemporarily,
                                        onDoubleTap = viewModel::exitFullscreen,
                                        onLeftKeyInFullscreen = {
                                            viewModel.showChannelPanelInFullscreen()
                                        },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onToggleMute = viewModel::toggleMute,
                                        onCycleAspect = viewModel::cycleAspectMode,
                                        onToggleFullscreen = viewModel::toggleFullscreen,
                                        onToggleFavorite = {
                                            playerState.currentChannel?.let(viewModel::toggleFavorite)
                                        },
                                        onPrevChannel = viewModel::playPreviousChannel,
                                        onNextChannel = viewModel::playNextChannel,
                                        onRetry = viewModel::retryCurrentStream,
                                        onOpenPlaylists = { viewModel.selectSection(AppSection.PLAYLISTS) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            } else if (isLandscape) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ChannelListPanel(
                                        channels = filteredChannels,
                                        categories = categories,
                                        selectedCategory = selectedCategory,
                                        searchQuery = searchQuery,
                                        sortOrder = sortOrder,
                                        playingChannelId = playerState.currentChannel?.id,
                                        listFocusRequester = listFocusRequester,
                                        playlistCount = playlists.size,
                                        isAllPlaylistsMode = isAllPlaylistsMode,
                                        playlistNameMap = playlistNameMap,
                                        onToggleAllPlaylistsMode = viewModel::toggleAllPlaylistsMode,
                                        onSelectCategory = viewModel::selectCategory,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onToggleSort = viewModel::toggleSortOrder,
                                        onChannelOkClick = viewModel::onChannelOkAction,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        mixCategories = mixCategories,
                                        selectedMixCategoryId = selectedMixCategoryId,
                                        onSelectMixCategory = viewModel::selectMixCategory,
                                        onManageMixCategories = viewModel::openMixManager,
                                        onOpenMixPicker = viewModel::openMixPicker,
                                        onRightKeyToPlayer = {
                                            viewModel.focusVideoPlayer()
                                            runCatching { playerFocusRequester.requestFocus() }
                                        },
                                        onOpenPlaylists = { viewModel.selectSection(AppSection.PLAYLISTS) },
                                        onOpenMenu = { viewModel.selectSection(AppSection.DASHBOARD) },
                                        modifier = Modifier
                                            .weight(0.33f)
                                            .fillMaxHeight()
                                    )

                                    PlayerViewport(
                                        exoPlayer = viewModel.exoPlayer,
                                        playerState = playerState,
                                        aspectMode = settings.aspectMode,
                                        isFullscreen = false,
                                        showOsd = showPlayerOsd,
                                        playerFocusRequester = playerFocusRequester,
                                        onSingleTapOrOk = viewModel::revealOsdTemporarily,
                                        onDoubleTap = viewModel::enterFullscreen,
                                        onLeftKeyInFullscreen = {},
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onToggleMute = viewModel::toggleMute,
                                        onCycleAspect = viewModel::cycleAspectMode,
                                        onToggleFullscreen = viewModel::toggleFullscreen,
                                        onToggleFavorite = {
                                            playerState.currentChannel?.let(viewModel::toggleFavorite)
                                        },
                                        onPrevChannel = viewModel::playPreviousChannel,
                                        onNextChannel = viewModel::playNextChannel,
                                        onRetry = viewModel::retryCurrentStream,
                                        onOpenPlaylists = { viewModel.selectSection(AppSection.PLAYLISTS) },
                                        modifier = Modifier
                                            .weight(0.67f)
                                            .fillMaxHeight()
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PlayerViewport(
                                        exoPlayer = viewModel.exoPlayer,
                                        playerState = playerState,
                                        aspectMode = settings.aspectMode,
                                        isFullscreen = false,
                                        showOsd = showPlayerOsd,
                                        playerFocusRequester = playerFocusRequester,
                                        onSingleTapOrOk = viewModel::revealOsdTemporarily,
                                        onDoubleTap = viewModel::enterFullscreen,
                                        onLeftKeyInFullscreen = {},
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onToggleMute = viewModel::toggleMute,
                                        onCycleAspect = viewModel::cycleAspectMode,
                                        onToggleFullscreen = viewModel::toggleFullscreen,
                                        onToggleFavorite = {
                                            playerState.currentChannel?.let(viewModel::toggleFavorite)
                                        },
                                        onPrevChannel = viewModel::playPreviousChannel,
                                        onNextChannel = viewModel::playNextChannel,
                                        onRetry = viewModel::retryCurrentStream,
                                        onOpenPlaylists = { viewModel.selectSection(AppSection.PLAYLISTS) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                    )

                                    ChannelListPanel(
                                        channels = filteredChannels,
                                        categories = categories,
                                        selectedCategory = selectedCategory,
                                        searchQuery = searchQuery,
                                        sortOrder = sortOrder,
                                        playingChannelId = playerState.currentChannel?.id,
                                        listFocusRequester = listFocusRequester,
                                        playlistCount = playlists.size,
                                        isAllPlaylistsMode = isAllPlaylistsMode,
                                        playlistNameMap = playlistNameMap,
                                        onToggleAllPlaylistsMode = viewModel::toggleAllPlaylistsMode,
                                        onSelectCategory = viewModel::selectCategory,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onToggleSort = viewModel::toggleSortOrder,
                                        onChannelOkClick = viewModel::onChannelOkAction,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        mixCategories = mixCategories,
                                        selectedMixCategoryId = selectedMixCategoryId,
                                        onSelectMixCategory = viewModel::selectMixCategory,
                                        onManageMixCategories = viewModel::openMixManager,
                                        onOpenMixPicker = viewModel::openMixPicker,
                                        onRightKeyToPlayer = {},
                                        onOpenPlaylists = { viewModel.selectSection(AppSection.PLAYLISTS) },
                                        onOpenMenu = { viewModel.selectSection(AppSection.DASHBOARD) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    )
                                }
                            }
                        }

                        AppSection.DASHBOARD -> {
                            DashboardScreen(
                                activePlaylist = activePlaylist,
                                currentChannel = playerState.currentChannel,
                                recentlyWatched = recentlyWatched,
                                favoriteChannels = favoriteChannels,
                                onPlayChannel = { viewModel.playChannel(it) },
                                onNavigate = viewModel::selectSection
                            )
                        }

                        AppSection.PLAYLISTS -> {
                            PlaylistManagerScreen(
                                playlists = playlists,
                                isBusy = isBusy,
                                onAddRemote = viewModel::addRemotePlaylist,
                                onImportLocal = viewModel::importLocalPlaylist,
                                onActivate = viewModel::activatePlaylist,
                                onRefresh = viewModel::refreshPlaylist,
                                onEdit = viewModel::editPlaylist,
                                onDelete = viewModel::deletePlaylist,
                                onOpenGithub = viewModel::openGithubBrowser
                            )
                        }

                        AppSection.SETTINGS -> {
                            SettingsScreen(
                                settings = settings,
                                onAutoLoadChange = viewModel::setAutoLoadPlaylist,
                                onAutoPlayChange = viewModel::setAutoPlayChannel,
                                onBufferChange = viewModel::setBufferSeconds,
                                onAccentChange = viewModel::setAccentTheme,
                                onSyncEpg = viewModel::syncGlobalEpg,
                                onPreferSubtitlesChange = viewModel::setPreferSubtitles,
                                onClearCache = viewModel::clearCache,
                                onOpenPlaylists = { viewModel.selectSection(AppSection.PLAYLISTS) }
                            )
                        }
                    }
                }
            }

            if (!isFullscreen) {
                statusBanner?.let { msg ->
                    Snackbar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                        action = {
                            TextButton(onClick = viewModel::dismissBanner) {
                                Text("OK", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    ) {
                        Text(msg)
                    }
                }
            }
        }
    }

    mixPickerChannel?.let { picked ->
        MixPickerDialog(
            channel = picked,
            isInMix = favoriteChannels.any { it.id == picked.id },
            categories = mixCategories,
            items = mixItems,
            onToggleMix = { viewModel.toggleFavorite(picked.copy(isFavorite = favoriteChannels.any { it.id == picked.id })) },
            onToggleCategory = { cat, add -> viewModel.setChannelInMixCategory(picked, cat.id, add) },
            onDismiss = viewModel::closeMixPicker
        )
    }

    if (showMixManager) {
        MixManagerDialog(
            categories = mixCategories,
            items = mixItems,
            onCreate = { name, done -> viewModel.createMixCategory(name, null, done) },
            onRename = { id, name, done -> viewModel.renameMixCategory(id, name, done) },
            onDelete = viewModel::deleteMixCategory,
            onDismiss = viewModel::closeMixManager
        )
    }

    if (githubState.isOpen) {
        GithubDownloadDialog(
            state = githubState,
            onQueryChange = viewModel::updateGithubQuery,
            onSearch = viewModel::githubSearch,
            onPickRepo = viewModel::githubPickRepo,
            onToggleFile = viewModel::githubToggleFile,
            onToggleSelectAll = viewModel::githubToggleSelectAll,
            onBack = viewModel::githubBackToRepoList,
            onDownload = viewModel::githubDownloadSelected,
            onDismiss = viewModel::closeGithubBrowser
        )
    }

    if (showExitDialog) {
        val exitFocus = remember { FocusRequester() }
        val cancelExitFocus = remember { FocusRequester() }
        var exitBtnFocused by remember { mutableStateOf(false) }
        var cancelBtnFocused by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(80)
            runCatching { exitFocus.requestFocus() }
        }

        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            containerColor = Color(0xFF0E1526),
            title = {
                Text("Keluar Aplikasi", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text("Apakah Anda ingin menutup NURFA IPTV PLAYER?", color = Color(0xFFE2E8F0))
            },
            confirmButton = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .focusRequester(exitFocus)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (exitBtnFocused) Color(0xFFEF4444) else Color(0xFF991B1B))
                        .border(
                            width = if (exitBtnFocused) 2.5.dp else 1.dp,
                            color = if (exitBtnFocused) Color.White else Color(0xFFEF4444),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .onFocusChanged { exitBtnFocused = it.isFocused }
                        .clickable {
                            showExitDialog = false
                            onExitApp()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Ya, Tutup Aplikasi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            },
            dismissButton = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .focusRequester(cancelExitFocus)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (cancelBtnFocused) Color(0xFF38BDF8) else Color(0xFF162038))
                        .border(
                            width = if (cancelBtnFocused) 2.5.dp else 1.dp,
                            color = if (cancelBtnFocused) Color.White else Color(0x4794A3B8),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .onFocusChanged { cancelBtnFocused = it.isFocused }
                        .clickable { showExitDialog = false }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        "Batal",
                        color = if (cancelBtnFocused) Color(0xFF070B14) else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        )
    }
}

@Composable
private fun TopGlassNavBar(
    subtitleText: String,
    currentSection: AppSection,
    firstTabFocusRequester: FocusRequester,
    onSelectSection: (AppSection) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0E1526))
            .border(1.dp, Color(0x3394A3B8), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Text("NF", color = Color(0xFF070B14), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("NURFA IPTV PLAYER", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text(subtitleText, color = primary, fontSize = 12.sp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val navItems = listOf(
                AppSection.LIVE_TV to "Live TV",
                AppSection.DASHBOARD to "Home",
                AppSection.PLAYLISTS to "Playlists",
                AppSection.SETTINGS to "Settings"
            )
            navItems.forEachIndexed { idx, (sec, label) ->
                val selected = currentSection == sec
                var isFocused by remember { mutableStateOf(false) }
                val chipBg = when {
                    isFocused -> Color(0xFF38BDF8)
                    selected -> primary
                    else -> Color(0xFF162038)
                }
                val chipText = if (isFocused || selected) Color(0xFF070B14) else Color(0xFFE2E8F0)
                val chipBorder = if (isFocused) Color.White else if (selected) primary else Color(0x3394A3B8)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = (if (idx == 0) Modifier.focusRequester(firstTabFocusRequester) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .background(chipBg)
                        .border(width = if (isFocused) 2.5.dp else 1.dp, color = chipBorder, shape = RoundedCornerShape(10.dp))
                        .onFocusChanged { isFocused = it.isFocused }
                        .clickable { onSelectSection(sec) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        color = chipText,
                        fontWeight = if (selected || isFocused) FontWeight.ExtraBold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
