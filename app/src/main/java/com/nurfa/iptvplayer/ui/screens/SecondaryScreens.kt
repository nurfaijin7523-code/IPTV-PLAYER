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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nurfa.iptvplayer.data.local.AccentTheme
import com.nurfa.iptvplayer.data.local.UserSettings
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import com.nurfa.iptvplayer.ui.AppSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onNavigate(AppSection.PLAYLISTS) }) {
                        Icon(Icons.Default.PlaylistPlay, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Playlist")
                    }
                    OutlinedButton(onClick = { onNavigate(AppSection.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Settings")
                    }
                }
            }
        }

        if (currentChannel != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF13203B)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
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
                    Button(onClick = {
                        onPlayChannel(currentChannel)
                        onNavigate(AppSection.LIVE_TV)
                    }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Tonton")
                    }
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
    Box(
        modifier = Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF10182C))
            .border(1.dp, Color(0x3394A3B8), RoundedCornerShape(12.dp))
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
    onDelete: (PlaylistEntity) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var localName by remember { mutableStateOf("Local M3U Playlist") }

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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("My Playlists (${playlists.size})", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add URL M3U")
                }
                OutlinedButton(onClick = {
                    localName = "Playlist Lokal ${playlists.size + 1}"
                    filePicker.launch(arrayOf("*/*"))
                }) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Import File")
                }
            }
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

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!pl.isActive) {
                                OutlinedButton(onClick = { onActivate(pl) }) {
                                    Text("Set Active", fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { onRefresh(pl) }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = primary)
                            }
                            IconButton(onClick = { editingPlaylist = pl }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                            }
                            IconButton(onClick = { onDelete(pl) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444))
                            }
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

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Playlist M3U / M3U8") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Playlist (mis. TV Indonesia)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL Playlist (.m3u / .m3u8)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = epg,
                        onValueChange = { epg = it },
                        label = { Text("URL EPG XMLTV (Opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (url.isNotBlank()) {
                            onAddRemote(name, url, epg)
                            showAddDialog = false
                        }
                    }
                ) {
                    Text("Simpan & Muat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Batal") }
            }
        )
    }

    editingPlaylist?.let { target ->
        var editName by remember { mutableStateOf(target.name) }
        var editUrl by remember { mutableStateOf(target.sourceUrl) }
        var editEpg by remember { mutableStateOf(target.epgUrl) }

        AlertDialog(
            onDismissRequest = { editingPlaylist = null },
            title = { Text("Edit Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nama Playlist") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!target.isLocalFile) {
                        OutlinedTextField(
                            value = editUrl,
                            onValueChange = { editUrl = it },
                            label = { Text("URL Playlist") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = editEpg,
                        onValueChange = { editEpg = it },
                        label = { Text("URL EPG XMLTV") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onEdit(target, editName, editUrl, editEpg)
                    editingPlaylist = null
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPlaylist = null }) { Text("Batal") }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings — NURFA IPTV PLAYER", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        OutlinedButton(onClick = onOpenPlaylists) {
            Text("Manage Playlists (Add / Edit / Refresh)")
        }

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
                    FilterChip(
                        selected = settings.accentTheme == theme,
                        onClick = { onAccentChange(theme) },
                        label = { Text(theme.label) }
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
            Button(onClick = { onSyncEpg(epgInput) }) {
                Text("Simpan & Sinkronisasi EPG")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onClearCache) {
                Text("Clear Logo Cache")
            }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF10182C))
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
