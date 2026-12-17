package com.nurfa.iptvplayer.ui.components

import android.view.LayoutInflater
import android.view.ViewGroup
import com.nurfa.iptvplayer.R
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nurfa.iptvplayer.data.local.AspectMode
import com.nurfa.iptvplayer.ui.PlayerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun PlayerViewport(
    exoPlayer: ExoPlayer,
    playerState: PlayerUiState,
    aspectMode: AspectMode,
    isFullscreen: Boolean,
    showOsd: Boolean,
    playerFocusRequester: FocusRequester,
    onSingleTapOrOk: () -> Unit,
    onDoubleTap: () -> Unit,
    onLeftKeyInFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onCycleAspect: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPrevChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onRetry: () -> Unit,
    onOpenPlaylists: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hasPlayerFocus by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val currentChannel = playerState.currentChannel

    Box(
        modifier = modifier
            .background(Color.Black)
            .border(
                width = if (hasPlayerFocus && !isFullscreen) 2.dp else 0.dp,
                color = if (hasPlayerFocus && !isFullscreen) primary else Color.Transparent,
                shape = RoundedCornerShape(if (isFullscreen) 0.dp else 14.dp)
            )
            .clip(RoundedCornerShape(if (isFullscreen) 0.dp else 14.dp))
            .then(
                if (currentChannel != null) {
                    Modifier
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA -> {
                                        onSingleTapOrOk()
                                        true
                                    }
                                    Key.DirectionLeft -> {
                                        if (isFullscreen) {
                                            onLeftKeyInFullscreen()
                                            true
                                        } else false
                                    }
                                    Key.Menu -> {
                                        if (isFullscreen) onLeftKeyInFullscreen() else onSingleTapOrOk()
                                        true
                                    }
                                    Key.ChannelUp, Key.PageUp, Key.DirectionUp -> {
                                        if (isFullscreen || event.key != Key.DirectionUp) {
                                            onNextChannel(); true
                                        } else false
                                    }
                                    Key.ChannelDown, Key.PageDown, Key.DirectionDown -> {
                                        if (isFullscreen || event.key != Key.DirectionDown) {
                                            onPrevChannel(); true
                                        } else false
                                    }
                                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                                        onTogglePlayPause(); true
                                    }
                                    Key.Info, Key.Guide -> {
                                        onSingleTapOrOk(); true
                                    }
                                    else -> false
                                }
                            } else false
                        }
                        .focusRequester(playerFocusRequester)
                        .onFocusChanged { hasPlayerFocus = it.isFocused }
                        .focusable()
                } else {
                    Modifier
                }
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onSingleTapOrOk() },
                    onDoubleTap = { onDoubleTap() }
                )
            }
    ) {
        if (currentChannel == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF132240), Color(0xFF070B14))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(primary.copy(alpha = 0.15f))
                            .border(1.5.dp, primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = "NURFA IPTV PLAYER",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                    Text(
                        text = "Pilih channel di daftar untuk mulai menonton.\nTekan OK 2x pada channel untuk Fullscreen.",
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    var btnFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = onOpenPlaylists,
                        modifier = Modifier
                            .focusRequester(playerFocusRequester)
                            .onFocusChanged { btnFocused = it.isFocused }
                            .border(
                                width = if (btnFocused) 2.5.dp else 0.dp,
                                color = if (btnFocused) Color.White else Color.Transparent,
                                shape = RoundedCornerShape(24.dp)
                            )
                    ) {
                        Text(
                            text = "Kelola Playlist M3U",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.exo_texture_player_view, null) as PlayerView).apply {
                        useController = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        player = exoPlayer
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                    view.resizeMode = when (aspectMode) {
                        AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (playerState.isBuffering) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC070B14))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = primary
                        )
                        Text("Buffering...", color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            playerState.errorMessage?.let { err ->
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE6111827))
                        .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(err, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Stream")
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showOsd,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xCC070B14),
                                    Color.Transparent,
                                    Color(0xE6070B14)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${currentChannel.channelNumber}  ${currentChannel.name}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = currentChannel.groupTitle,
                                    color = primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (playerState.videoResolution.isNotEmpty()) {
                                    Text(
                                        text = "• ${playerState.videoResolution}",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    text = "• ${aspectMode.label}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (currentChannel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (currentChannel.isFavorite) Color(0xFFEF4444) else Color.White
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                    ) {
                        playerState.epgNow?.let { nowProg ->
                            val duration = (nowProg.endTime - nowProg.startTime).coerceAtLeast(1L)
                            val elapsed = (System.currentTimeMillis() - nowProg.startTime).coerceIn(0L, duration)
                            val progress = elapsed.toFloat() / duration.toFloat()

                            Text(
                                text = "NOW (${timeFormat.format(Date(nowProg.startTime))}): ${nowProg.title}",
                                color = primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .height(3.dp),
                                color = primary,
                                trackColor = Color(0xFF334155)
                            )
                            playerState.epgNext?.let { nextProg ->
                                Text(
                                    text = "NEXT (${timeFormat.format(Date(nextProg.startTime))}): ${nextProg.title}",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = onPrevChannel) {
                                    Icon(Icons.Default.SkipPrevious, "Previous", tint = Color.White)
                                }
                                IconButton(onClick = onTogglePlayPause) {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = primary
                                    )
                                }
                                IconButton(onClick = onNextChannel) {
                                    Icon(Icons.Default.SkipNext, "Next", tint = Color.White)
                                }
                                IconButton(onClick = onToggleMute) {
                                    Icon(
                                        imageVector = if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Mute",
                                        tint = Color.White
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = onCycleAspect) {
                                    Icon(Icons.Default.AspectRatio, "Aspect Ratio", tint = Color.White)
                                }
                                IconButton(onClick = onToggleFullscreen) {
                                    Icon(
                                        imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                        contentDescription = "Fullscreen",
                                        tint = primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
