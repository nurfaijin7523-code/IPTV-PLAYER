package com.nurfa.iptvplayer.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nurfa.iptvplayer.data.local.AccentTheme
import com.nurfa.iptvplayer.data.local.UserSettings
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import com.nurfa.iptvplayer.data.util.PlaylistUrl
import com.nurfa.iptvplayer.ui.AppSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TvActionButton(
    text: String,
    icon: ImageVector? = null,
    isPrimary: Boolean = true,
    isDanger: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary

    val bgColor = when {
        !enabled -> Color(0xFF1E293B)
        isFocused && isDanger -> Color(0xFFEF4444)
        isFocused -> Color(0xFF38BDF8)
        isDanger -> Color(0x33EF4444)
        isPrimary -> primary
        else -> Color(0xFF162038)
    }
    val contentColor = when {
        !enabled -> Color(0xFF64748B)
        isFocused -> Color(0xFF070B14)
        isDanger -> Color(0xFFFCA5A5)
        isPrimary -> Color(0xFF070B14)
        else -> Color.White
    }
    val borderColor = when {
        isFocused -> Color.White
        isDanger -> Color(0xFFEF4444)
        isPrimary -> primary
        else -> Color(0x4794A3B8)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(width = if (isFocused) 2.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(10.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = text, tint = contentColor, modifier = Modifier.size(16.dp))
                if (text.isNotEmpty()) Spacer(Modifier.width(6.dp))
            }
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun DashboardScreen(
    activePlaylist: PlaylistEntity?,
    currentChannel: ChannelEntity?,
    recentlyWatched: List<ChannelEntity>,
    favoriteChannels: List<ChannelEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onNavigate: (AppSection) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF10192E))
                .border(1.dp, primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NF • NURFA IPTV PLAYER",
                        color = primary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (activePlaylist != null)
                            "Playlist Aktif: ${activePlaylist.name} (${activePlaylist.channelCount} Channel)"
                        else
                            "Belum ada playlist aktif. Tambahkan M3U untuk mulai.",
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton(
                        text = "Playlist",
                        icon = Icons.Default.PlaylistPlay,
                        isPrimary = true,
                        modifier = Modifier.focusRequester(firstFocus),
                        onClick = { onNavigate(AppSection.PLAYLISTS) }
                    )
                    TvActionButton(
                        text = "Settings",
                        icon = Icons.Default.Settings,
                        isPrimary = false,
                        onClick = { onNavigate(AppSection.SETTINGS) }
                    )
                }
            }
        }

        if (currentChannel != null) {
            var cardFocused by remember { mutableStateOf(false) }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (cardFocused) Color(0xFF1E3A6E) else Color(0xFF13203B)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (cardFocused) 2.5.dp else 1.dp,
                        color = if (cardFocused) Color(0xFF38BDF8) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .onFocusChanged { cardFocused = it.isFocused }
                    .clickable {
                        onPlayChannel(currentChannel)
                        onNavigate(AppSection.LIVE_TV)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CONTINUE WATCHING", color = primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(currentChannel.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(currentChannel.groupTitle, color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                    TvActionButton(
                        text = "Tonton",
                        icon = Icons.Default.PlayArrow,
                        isPrimary = true,
                        onClick = {
                            onPlayChannel(currentChannel)
                            onNavigate(AppSection.LIVE_TV)
                        }
                    )
                }
            }
        }

        Text("Favorite Channels (${favoriteChannels.size})", color = Color.White, fontWeight = FontWeight.Bold)
        if (favoriteChannels.isEmpty()) {
            Text("Belum ada channel favorit.", color = Color(0xFF94A3B8), fontSize = 12.sp)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(favoriteChannels, key = { it.id }) { ch ->
                    ChannelTileCard(channel = ch, onClick = {
                        onPlayChannel(ch)
                        onNavigate(AppSection.LIVE_TV)
                    })
                }
            }
        }

        Text("Recently Watched (${recentlyWatched.size})", color = Color.White, fontWeight = FontWeight.Bold)
        if (recentlyWatched.isEmpty()) {
            Text("Belum ada riwayat tontonan.", color = Color(0xFF94A3B8), fontSize = 12.sp)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(recentlyWatched, key = { it.id }) { ch ->
                    ChannelTileCard(channel = ch, onClick = {
                        onPlayChannel(ch)
                        onNavigate(AppSection.LIVE_TV)
                    })
                }
            }
        }
    }
}

@Composable
private fun ChannelTileCard(channel: ChannelEntity, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(155.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isFocused) Color(0xFF1E3A6E) else Color(0xFF10182C))
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) Color(0xFF38BDF8) else Color(0x3394A3B8),
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Column {
            Text("#${channel.channelNumber}", color = primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = channel.name,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = channel.groupTitle,
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlaylistManagerScreen(
    playlists: List<PlaylistEntity>,
    isBusy: Boolean,
    onAddRemote: (String, String, String) -> Unit,
    onImportLocal: (String, Uri) -> Unit,
    onActivate: (PlaylistEntity) -> Unit,
    onRefresh: (PlaylistEntity) -> Unit,
    onEdit: (PlaylistEntity, String, String, String) -> Unit,
    onDelete: (PlaylistEntity) -> Unit,
    onOpenGithub: () -> Unit = {}
) {
    val primary = MaterialTheme.colorScheme.primary
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var localName by remember { mutableStateOf("Local M3U Playlist") }
    val addBtnFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        runCatching { addBtnFocusRequester.requestFocus() }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportLocal(localName, uri)
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("My Playlists (${playlists.size})", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            TvActionButton(
                text = "Add URL M3U",
                icon = Icons.Default.Add,
                isPrimary = true,
                modifier = Modifier.focusRequester(addBtnFocusRequester),
                onClick = { showAddDialog = true }
            )
            TvActionButton(
                text = "Download GitHub",
                icon = Icons.Default.CloudDownload,
                isPrimary = false,
                onClick = onOpenGithub
            )
            TvActionButton(
                text = "Import File",
                icon = Icons.Default.FolderOpen,
                isPrimary = false,
                onClick = {
                    localName = "Playlist Lokal ${playlists.size + 1}"
                    filePicker.launch(arrayOf("*/*"))
                }
            )
        }

        if (isBusy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = primary)
                Spacer(Modifier.width(8.dp))
                Text("Memproses playlist di latar belakang...", color = primary, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(playlists, key = { it.id }) { pl ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (pl.isActive) Color(0xFF132240) else Color(0xFF10182C))
                        .border(
                            width = if (pl.isActive) 1.5.dp else 1.dp,
                            color = if (pl.isActive) primary else Color(0x3394A3B8),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(pl.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                if (pl.isActive) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = primary, modifier = Modifier.size(16.dp))
                                    Text(" AKTIF", color = primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "${pl.channelCount} Channel • Update: ${dateFormatter.format(Date(pl.lastUpdated))}",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!pl.isActive) {
                                TvActionButton(
                                    text = "Set Active",
                                    isPrimary = false,
                                    onClick = { onActivate(pl) }
                                )
                            }
                            TvActionButton(
                                text = "",
                                icon = Icons.Default.Refresh,
                                isPrimary = false,
                                onClick = { onRefresh(pl) }
                            )
                            TvActionButton(
                                text = "",
                                icon = Icons.Default.Edit,
                                isPrimary = false,
                                onClick = { editingPlaylist = pl }
                            )
                            TvActionButton(
                                text = "",
                                icon = Icons.Default.Delete,
                                isPrimary = false,
                                isDanger = true,
                                onClick = { onDelete(pl) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var epg by remember { mutableStateOf("") }
        var showEpg by remember { mutableStateOf(false) }

        val nameFocus = remember { FocusRequester() }
        val urlFocus = remember { FocusRequester() }
        val epgFocus = remember { FocusRequester() }
        val saveFocus = remember { FocusRequester() }
        val cancelFocus = remember { FocusRequester() }
        val epgToggleFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val normalizedUrl = remember(url) { PlaylistUrl.normalize(url) }

        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(150)
            runCatching { nameFocus.requestFocus() }
        }

        // Kolom EPG baru muncul setelah tombol "+ EPG" ditekan; fokus dipindah setelah tampil.
        LaunchedEffect(showEpg) {
            if (showEpg) {
                kotlinx.coroutines.delay(80)
                runCatching { epgFocus.requestFocus() }
            }
        }

        val tfColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF38BDF8),
            unfocusedBorderColor = Color(0xFF475569),
            focusedContainerColor = Color(0xFF162442),
            unfocusedContainerColor = Color(0xFF0D1526),
            focusedLabelColor = Color(0xFF38BDF8),
            unfocusedLabelColor = Color(0xFF94A3B8)
        )

        val doSave = {
            if (url.isNotBlank()) {
                keyboard?.hide()
                val finalName = name.ifBlank { PlaylistUrl.suggestName(normalizedUrl) }
                onAddRemote(finalName, normalizedUrl, epg.trim())
                showAddDialog = false
            }
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color(0xFF0E1526),
            title = {
                Text("Tambah Playlist M3U / M3U8", color = primary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("1. Nama Playlist (mis. TV Indonesia)") },
                        singleLine = true,
                        colors = tfColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                keyboard?.hide()
                                runCatching { urlFocus.requestFocus() }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                                    keyboard?.hide()
                                    runCatching { urlFocus.requestFocus() }
                                    true
                                } else false
                            }
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("2. URL Playlist (.m3u / .m3u8)") },
                        singleLine = true,
                        colors = tfColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        // Selesai mengetik URL -> langsung ke tombol "Simpan & Muat"
                        keyboardActions = KeyboardActions(
                            onDone = {
                                keyboard?.hide()
                                runCatching { saveFocus.requestFocus() }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(urlFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    when (ev.key) {
                                        Key.DirectionUp -> {
                                            keyboard?.hide()
                                            runCatching { nameFocus.requestFocus() }
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            keyboard?.hide()
                                            if (showEpg) runCatching { epgFocus.requestFocus() }
                                            else runCatching { saveFocus.requestFocus() }
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                    )
                    if (url.isNotBlank() && normalizedUrl != url.trim()) {
                        Text(
                            text = "✓ Link dirapikan otomatis:\n$normalizedUrl",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // URL EPG hanya muncul bila diminta lewat tombol "+ EPG"
                    if (showEpg) {
                        OutlinedTextField(
                            value = epg,
                            onValueChange = { epg = it },
                            label = { Text("3. URL EPG XMLTV (Opsional)") },
                            singleLine = true,
                            colors = tfColors,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboard?.hide()
                                    runCatching { saveFocus.requestFocus() }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(epgFocus)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        when (ev.key) {
                                            Key.DirectionUp -> {
                                                keyboard?.hide()
                                                runCatching { urlFocus.requestFocus() }
                                                true
                                            }
                                            Key.DirectionDown -> {
                                                keyboard?.hide()
                                                runCatching { saveFocus.requestFocus() }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                        )
                    }
                }
            },
            confirmButton = {
                TvActionButton(
                    text = "Simpan & Muat",
                    isPrimary = true,
                    modifier = Modifier
                        .focusRequester(saveFocus)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown) {
                                when (ev.key) {
                                    Key.DirectionUp -> {
                                        if (showEpg) runCatching { epgFocus.requestFocus() }
                                        else runCatching { urlFocus.requestFocus() }
                                        true
                                    }
                                    Key.DirectionLeft -> {
                                        if (!showEpg) runCatching { epgToggleFocus.requestFocus() }
                                        else runCatching { cancelFocus.requestFocus() }
                                        true
                                    }
                                    else -> false
                                }
                            } else false
                        },
                    onClick = { doSave() }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton(
                        text = "Batal",
                        isPrimary = false,
                        modifier = Modifier
                            .focusRequester(cancelFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    when (ev.key) {
                                        Key.DirectionUp -> {
                                            if (showEpg) runCatching { epgFocus.requestFocus() }
                                            else runCatching { urlFocus.requestFocus() }
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            if (!showEpg) runCatching { epgToggleFocus.requestFocus() }
                                            else runCatching { saveFocus.requestFocus() }
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            },
                        onClick = { showAddDialog = false }
                    )
                    if (!showEpg) {
                        TvActionButton(
                            text = "+ EPG",
                            isPrimary = false,
                            modifier = Modifier
                                .focusRequester(epgToggleFocus)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        when (ev.key) {
                                            Key.DirectionUp -> {
                                                runCatching { urlFocus.requestFocus() }
                                                true
                                            }
                                            Key.DirectionLeft -> {
                                                runCatching { cancelFocus.requestFocus() }
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                runCatching { saveFocus.requestFocus() }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                },
                            onClick = { showEpg = true }
                        )
                    }
                }
            }
        )
    }

    editingPlaylist?.let { target ->
        var editName by remember { mutableStateOf(target.name) }
        var editUrl by remember { mutableStateOf(target.sourceUrl) }
        var editEpg by remember { mutableStateOf(target.epgUrl) }

        val eNameFocus = remember { FocusRequester() }
        val eUrlFocus = remember { FocusRequester() }
        val eEpgFocus = remember { FocusRequester() }
        val eSaveFocus = remember { FocusRequester() }
        val eCancelFocus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current

        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(150)
            runCatching { eNameFocus.requestFocus() }
        }

        val tfColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF38BDF8),
            unfocusedBorderColor = Color(0xFF475569),
            focusedContainerColor = Color(0xFF162442),
            unfocusedContainerColor = Color(0xFF0D1526)
        )

        AlertDialog(
            onDismissRequest = { editingPlaylist = null },
            containerColor = Color(0xFF0E1526),
            title = { Text("Edit Playlist", color = primary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nama Playlist") },
                        singleLine = true,
                        colors = tfColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = {
                            keyboard?.hide()
                            if (!target.isLocalFile) runCatching { eUrlFocus.requestFocus() }
                            else runCatching { eEpgFocus.requestFocus() }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(eNameFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                                    keyboard?.hide()
                                    if (!target.isLocalFile) runCatching { eUrlFocus.requestFocus() }
                                    else runCatching { eEpgFocus.requestFocus() }
                                    true
                                } else false
                            }
                    )
                    if (!target.isLocalFile) {
                        OutlinedTextField(
                            value = editUrl,
                            onValueChange = { editUrl = it },
                            label = { Text("URL Playlist") },
                            singleLine = true,
                            colors = tfColors,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = {
                                keyboard?.hide()
                                runCatching { eEpgFocus.requestFocus() }
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(eUrlFocus)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        when (ev.key) {
                                            Key.DirectionUp -> {
                                                keyboard?.hide(); runCatching { eNameFocus.requestFocus() }; true
                                            }
                                            Key.DirectionDown -> {
                                                keyboard?.hide(); runCatching { eEpgFocus.requestFocus() }; true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                        )
                    }
                    OutlinedTextField(
                        value = editEpg,
                        onValueChange = { editEpg = it },
                        label = { Text("URL EPG XMLTV") },
                        singleLine = true,
                        colors = tfColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            keyboard?.hide()
                            runCatching { eSaveFocus.requestFocus() }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(eEpgFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    when (ev.key) {
                                        Key.DirectionUp -> {
                                            keyboard?.hide()
                                            if (!target.isLocalFile) runCatching { eUrlFocus.requestFocus() }
                                            else runCatching { eNameFocus.requestFocus() }
                                            true
                                        }
                                        Key.DirectionDown -> {
                                            keyboard?.hide(); runCatching { eSaveFocus.requestFocus() }; true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                    )
                }
            },
            confirmButton = {
                TvActionButton(
                    text = "Simpan",
                    isPrimary = true,
                    modifier = Modifier
                        .focusRequester(eSaveFocus)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionUp) {
                                runCatching { eEpgFocus.requestFocus() }; true
                            } else false
                        },
                    onClick = {
                        onEdit(target, editName, editUrl, editEpg)
                        editingPlaylist = null
                    }
                )
            },
            dismissButton = {
                TvActionButton(
                    text = "Batal",
                    isPrimary = false,
                    modifier = Modifier.focusRequester(eCancelFocus),
                    onClick = { editingPlaylist = null }
                )
            }
        )
    }
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    onAutoLoadChange: (Boolean) -> Unit,
    onAutoPlayChange: (Boolean) -> Unit,
    onBufferChange: (Int) -> Unit,
    onAccentChange: (AccentTheme) -> Unit,
    onSyncEpg: (String) -> Unit,
    onPreferSubtitlesChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onOpenPlaylists: () -> Unit
) {
    var epgInput by remember(settings.globalEpgUrl) { mutableStateOf(settings.globalEpgUrl) }
    var bufferSlider by remember(settings.bufferSeconds) { mutableFloatStateOf(settings.bufferSeconds.toFloat()) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings — NURFA IPTV PLAYER", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        TvActionButton(
            text = "Manage Playlists (Add / Edit / Refresh)",
            icon = Icons.Default.PlaylistPlay,
            isPrimary = true,
            modifier = Modifier.focusRequester(firstFocus),
            onClick = onOpenPlaylists
        )

        SettingToggleRow(
            title = "Auto Load Last Playlist",
            subtitle = "Muat playlist terakhir secara otomatis saat aplikasi dibuka",
            checked = settings.autoLoadLastPlaylist,
            onCheckedChange = onAutoLoadChange
        )
        SettingToggleRow(
            title = "Auto Play Last Channel",
            subtitle = "Langsung memutar channel terakhir ditonton saat startup",
            checked = settings.autoPlayLastChannel,
            onCheckedChange = onAutoPlayChange
        )
        SettingToggleRow(
            title = "Prefer Subtitles (Jika Tersedia)",
            subtitle = "Aktifkan track subtitle otomatis pada stream VOD/Live",
            checked = settings.preferSubtitles,
            onCheckedChange = onPreferSubtitlesChange
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF10182C))
                .padding(14.dp)
        ) {
            Text("Buffer Configuration: ${bufferSlider.toInt()} detik", color = Color.White, fontWeight = FontWeight.SemiBold)
            Slider(
                value = bufferSlider,
                onValueChange = { bufferSlider = it },
                onValueChangeFinished = { onBufferChange(bufferSlider.toInt()) },
                valueRange = 5f..45f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF10182C))
                .padding(14.dp)
        ) {
            Text("Theme Accent", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentTheme.entries.forEach { theme ->
                    TvActionButton(
                        text = theme.label,
                        isPrimary = settings.accentTheme == theme,
                        onClick = { onAccentChange(theme) }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF10182C))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("EPG / TV Guide XMLTV URL", color = Color.White, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = epgInput,
                onValueChange = { epgInput = it },
                placeholder = { Text("https://example.com/epg.xml") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            TvActionButton(
                text = "Simpan & Sinkronisasi EPG",
                isPrimary = true,
                onClick = { onSyncEpg(epgInput) }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvActionButton(
                text = "Clear Logo Cache",
                isPrimary = false,
                onClick = onClearCache
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0E1526))
                .padding(14.dp)
        ) {
            Column {
                Text("About NURFA IPTV PLAYER v1.0.0", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(
                    "Aplikasi IPTV Player Android Native (Kotlin + Jetpack Compose + Media3 ExoPlayer). " +
                        "Dioptimalkan untuk Android TV Box B866F & Smartphone Android. " +
                        "Aplikasi ini tidak menyediakan konten siaran bawaan; pengguna menggunakan playlist M3U miliknya sendiri.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isFocused) Color(0xFF1E3A6E) else Color(0xFF10182C))
            .border(
                width = if (isFocused) 2.5.dp else 1.dp,
                color = if (isFocused) Color(0xFF38BDF8) else Color(0x2294A3B8),
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onCheckedChange(!checked) }
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
