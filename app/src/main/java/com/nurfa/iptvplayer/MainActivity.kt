package com.nurfa.iptvplayer

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.nurfa.iptvplayer.ui.AppSection
import com.nurfa.iptvplayer.ui.MainViewModel
import com.nurfa.iptvplayer.ui.components.ChannelListPanel
import com.nurfa.iptvplayer.ui.components.PlayerViewport
import com.nurfa.iptvplayer.ui.screens.DashboardScreen
import com.nurfa.iptvplayer.ui.screens.PlaylistManagerScreen
import com.nurfa.iptvplayer.ui.screens.SettingsScreen
import com.nurfa.iptvplayer.ui.theme.DeepNavyBg
import com.nurfa.iptvplayer.ui.theme.NurfaIptvTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    // Indikator kode tombol remote di pojok kanan atas (untuk diagnosis).
    // Set ke false jika sudah tidak diperlukan.
    private val showKeyDebug = true
    private val keyDebug = mutableStateOf("")

    /** Cari view Compose (AndroidComposeView) di dalam content. */
    private fun findComposeFocusTarget(): View? {
        val content = findViewById<ViewGroup>(android.R.id.content) ?: return null
        var v: View? = content.getChildAt(0)
        while (v is ViewGroup && v.childCount > 0 && v.javaClass.name != "androidx.compose.ui.platform.AndroidComposeView") {
            v = v.getChildAt(0)
        }
        return v
    }

    /** Pastikan fokus Android ada di Compose, bukan hilang / dicuri view lain. */
    private fun ensureComposeFocus() {
        val target = findComposeFocusTarget() ?: return
        val cur = currentFocus
        if (cur == null || (cur !== target && cur.javaClass.name != "androidx.compose.ui.platform.AndroidComposeView")) {
            target.isFocusable = true
            target.isFocusableInTouchMode = true
            target.requestFocus()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.post { ensureComposeFocus() }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.post { ensureComposeFocus() }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (showKeyDebug && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            keyDebug.value = "KEY ${event.keyCode} ${KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")}"
        }
        ensureComposeFocus()
        val mapped = when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_START -> KeyEvent.KEYCODE_DPAD_CENTER
            else -> event.keyCode
        }
        if (mapped != event.keyCode) {
            return super.dispatchKeyEvent(
                KeyEvent(
                    event.downTime, event.eventTime, event.action, mapped,
                    event.repeatCount, event.metaState, event.deviceId,
                    event.scanCode, event.flags, event.source
                )
            )
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        // Setbox seperti B866F sering TIDAK melapor UI_MODE_TYPE_TELEVISION,
        // jadi deteksi diperluas: leanback / feature TV / tanpa layar sentuh.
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
                Box(modifier = Modifier.fillMaxSize()) {
                    NurfaMainApp(viewModel = viewModel, isTvDevice = isTvDevice)
                    val dbg = keyDebug.value
                    LaunchedEffect(dbg) {
                        if (dbg.isNotEmpty()) {
                            kotlinx.coroutines.delay(3000)
                            keyDebug.value = ""
                        }
                    }
                    if (showKeyDebug && dbg.isNotEmpty()) {
                        Text(
                            text = dbg,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC000000))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NurfaMainApp(viewModel: MainViewModel, isTvDevice: Boolean) {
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
    val currentSection by viewModel.currentSection.collectAsState()
    val isFullscreen by viewModel.isFullscreen.collectAsState()
    val isChannelPanelVisible by viewModel.isChannelPanelVisible.collectAsState()
    val showPlayerOsd by viewModel.showPlayerOsd.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val playerState by viewModel.playerState.collectAsState()

    val listFocusRequester = remember { FocusRequester() }
    val playerFocusRequester = remember { FocusRequester() }

    // Fokus awal: tanpa ini remote "mati" karena tidak ada elemen yang terfokus.
    LaunchedEffect(currentSection, isFullscreen, isChannelPanelVisible, filteredChannels.isNotEmpty()) {
        if (currentSection != AppSection.LIVE_TV) return@LaunchedEffect
        kotlinx.coroutines.delay(150)
        if (isFullscreen) {
            if (isChannelPanelVisible) runCatching { listFocusRequester.requestFocus() }
            else runCatching { playerFocusRequester.requestFocus() }
        } else if (filteredChannels.isNotEmpty()) {
            runCatching { listFocusRequester.requestFocus() }
        } else {
            runCatching { playerFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = isFullscreen || currentSection != AppSection.LIVE_TV) {
        when {
            isFullscreen && isChannelPanelVisible -> viewModel.focusVideoPlayer()
            isFullscreen -> viewModel.exitFullscreen()
            currentSection != AppSection.LIVE_TV -> viewModel.selectSection(AppSection.LIVE_TV)
        }
    }

    Scaffold(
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
                        activePlaylistName = activePlaylist?.name ?: "Belum Ada Playlist",
                        channelCount = activePlaylist?.channelCount ?: 0,
                        currentSection = currentSection,
                        onSelectSection = viewModel::selectSection
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (currentSection) {
                        AppSection.LIVE_TV -> {
                            if (isFullscreen) {
                                Box(modifier = Modifier.fillMaxSize()) {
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
                                            runCatching { listFocusRequester.requestFocus() }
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
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    if (isChannelPanelVisible) {
                                        ChannelListPanel(
                                            channels = filteredChannels,
                                            categories = categories,
                                            selectedCategory = selectedCategory,
                                            searchQuery = searchQuery,
                                            sortOrder = sortOrder,
                                            playingChannelId = playerState.currentChannel?.id,
                                            listFocusRequester = listFocusRequester,
                                            onSelectCategory = viewModel::selectCategory,
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onToggleSort = viewModel::toggleSortOrder,
                                            onChannelOkClick = viewModel::onChannelOkAction,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onRightKeyToPlayer = {
                                                viewModel.focusVideoPlayer()
                                                runCatching { playerFocusRequester.requestFocus() }
                                            },
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(0.34f)
                                                .padding(12.dp)
                                        )
                                    }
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
                                        onSelectCategory = viewModel::selectCategory,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onToggleSort = viewModel::toggleSortOrder,
                                        onChannelOkClick = viewModel::onChannelOkAction,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onRightKeyToPlayer = {
                                            viewModel.focusVideoPlayer()
                                            runCatching { playerFocusRequester.requestFocus() }
                                        },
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
                                        onSelectCategory = viewModel::selectCategory,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onToggleSort = viewModel::toggleSortOrder,
                                        onChannelOkClick = viewModel::onChannelOkAction,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onRightKeyToPlayer = {},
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
                                onDelete = viewModel::deletePlaylist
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

@Composable
private fun TopGlassNavBar(
    activePlaylistName: String,
    channelCount: Int,
    currentSection: AppSection,
    onSelectSection: (AppSection) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xE60E1526))
            .border(1.dp, Color(0x3394A3B8), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Text("NF", color = Color(0xFF070B14), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("NURFA IPTV PLAYER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("$activePlaylistName ($channelCount ch)", color = primary, fontSize = 11.sp)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val navItems = listOf(
                AppSection.LIVE_TV to "Live TV",
                AppSection.DASHBOARD to "Home",
                AppSection.PLAYLISTS to "Playlists",
                AppSection.SETTINGS to "Settings"
            )
            navItems.forEach { (sec, label) ->
                val selected = currentSection == sec
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSection(sec) },
                    label = {
                        Text(
                            text = label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary,
                        selectedLabelColor = Color(0xFF070B14),
                        containerColor = Color(0xFF162038),
                        labelColor = Color(0xFFE2E8F0)
                    )
                )
            }
        }
    }
}
