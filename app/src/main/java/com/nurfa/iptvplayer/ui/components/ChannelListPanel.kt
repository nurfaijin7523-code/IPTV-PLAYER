package com.nurfa.iptvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.MixCategoryEntity
import com.nurfa.iptvplayer.ui.SortOrder
import kotlinx.coroutines.launch

@Composable
fun ChannelListPanel(
    channels: List<ChannelEntity>,
    categories: List<String>,
    selectedCategory: String,
    searchQuery: String,
    sortOrder: SortOrder,
    playingChannelId: Long?,
    listFocusRequester: FocusRequester,
    playlistCount: Int = 1,
    isAllPlaylistsMode: Boolean = false,
    playlistNameMap: Map<Long, String> = emptyMap(),
    onToggleAllPlaylistsMode: () -> Unit = {},
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSort: () -> Unit,
    onChannelOkClick: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onRightKeyToPlayer: () -> Unit,
    onOpenPlaylists: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    mixCategories: List<MixCategoryEntity> = emptyList(),
    selectedMixCategoryId: Long = 0L,
    onSelectMixCategory: (Long) -> Unit = {},
    onManageMixCategories: () -> Unit = {},
    onOpenMixPicker: (ChannelEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val playlistBtnFocusRequester = remember { FocusRequester() }
    val menuBtnFocusRequester = remember { FocusRequester() }
    val categoryFocusRequester = remember { FocusRequester() }
    val mixSubFocusRequester = remember { FocusRequester() }
    val sortFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val showSourcePlaylistTag = isAllPlaylistsMode || selectedCategory == "MY MIX"

    val activeChannelIndex = remember(channels, playingChannelId) {
        if (playingChannelId == null) 0
        else channels.indexOfFirst { it.id == playingChannelId }.coerceAtLeast(0)
    }

    val isMixSelected = selectedCategory == "MY MIX"
    val focusListFromChips: () -> Unit = {
        coroutineScope.launch {
            lazyListState.scrollToItem(activeChannelIndex)
            runCatching { listFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(Unit) {
        if (channels.isNotEmpty() && activeChannelIndex in channels.indices) {
            lazyListState.scrollToItem(activeChannelIndex)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1120))
            .border(1.dp, Color(0x3394A3B8), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        // Quick Action Row: "+ Playlist" | "Semua PL" (if >1 playlist) | "Menu"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            var plFocused by remember { mutableStateOf(false) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(playlistBtnFocusRequester)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (plFocused) Color(0xFF38BDF8) else primary)
                    .border(
                        width = if (plFocused) 2.dp else 1.dp,
                        color = if (plFocused) Color.White else primary,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .onFocusChanged { plFocused = it.isFocused }
                    .clickable { onOpenPlaylists() }
                    .padding(horizontal = 6.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF070B14), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Playlist", color = Color(0xFF070B14), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
                }
            }

            if (playlistCount > 1) {
                var mixFocused by remember { mutableStateOf(false) }
                val mixBg = when {
                    mixFocused -> Color(0xFF38BDF8)
                    isAllPlaylistsMode -> Color(0xFF10B981)
                    else -> Color(0xFF162038)
                }
                val mixText = if (mixFocused || isAllPlaylistsMode) Color(0xFF070B14) else Color.White
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(mixBg)
                        .border(
                            width = if (mixFocused) 2.dp else 1.dp,
                            color = if (mixFocused) Color.White else if (isAllPlaylistsMode) Color(0xFF10B981) else Color(0x3394A3B8),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { mixFocused = it.isFocused }
                        .clickable { onToggleAllPlaylistsMode() }
                        .padding(horizontal = 6.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = mixText, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (isAllPlaylistsMode) "Semua PL" else "1 PL Aktif",
                            color = mixText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            var menuFocused by remember { mutableStateOf(false) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(menuBtnFocusRequester)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (menuFocused) Color(0xFF38BDF8) else Color(0xFF162038))
                    .border(
                        width = if (menuFocused) 2.dp else 1.dp,
                        color = if (menuFocused) Color.White else Color(0x3394A3B8),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .onFocusChanged { menuFocused = it.isFocused }
                    .clickable { onOpenMenu() }
                    .padding(horizontal = 6.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Home,
                        contentDescription = null,
                        tint = if (menuFocused) Color(0xFF070B14) else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "Menu",
                        color = if (menuFocused) Color(0xFF070B14) else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }

            var sortFocused by remember { mutableStateOf(false) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .focusRequester(sortFocusRequester)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sortFocused) Color(0xFF38BDF8) else Color(0xFF162038))
                    .border(
                        width = if (sortFocused) 2.dp else 1.dp,
                        color = if (sortFocused) Color.White else Color(0x3394A3B8),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .onFocusChanged { sortFocused = it.isFocused }
                    .clickable { onToggleSort() }
            ) {
                Icon(
                    imageVector = Icons.Default.SortByAlpha,
                    contentDescription = sortOrder.label,
                    tint = if (sortFocused) Color(0xFF070B14) else primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Category Chips Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = categories,
                key = { _, cat -> cat },
                contentType = { _, _ -> "category_chip" }
            ) { idx, cat ->
                val selected = cat.equals(selectedCategory, ignoreCase = true)
                var catFocused by remember { mutableStateOf(false) }
                val isMixTab = cat == "MY MIX"

                val chipBg = when {
                    catFocused -> Color(0xFF38BDF8)
                    selected && isMixTab -> Color(0xFFEF4444)
                    selected -> primary
                    isMixTab -> Color(0x33EF4444)
                    else -> Color(0xFF162038)
                }
                val chipText = when {
                    catFocused -> Color(0xFF070B14)
                    selected && isMixTab -> Color.White
                    selected -> Color(0xFF070B14)
                    isMixTab -> Color(0xFFFCA5A5)
                    else -> Color(0xFFCBD5E1)
                }
                val chipBorder = when {
                    catFocused -> Color.White
                    selected && isMixTab -> Color(0xFFFCA5A5)
                    selected -> primary
                    isMixTab -> Color(0x66EF4444)
                    else -> Color(0x3394A3B8)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = (if (idx == 0) Modifier.focusRequester(categoryFocusRequester) else Modifier)
                        .clip(RoundedCornerShape(8.dp))
                        .background(chipBg)
                        .border(width = if (catFocused) 2.dp else 1.dp, color = chipBorder, shape = RoundedCornerShape(8.dp))
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown &&
                                channels.isNotEmpty() && !isMixSelected
                            ) {
                                focusListFromChips()
                                true
                            } else false
                        }
                        .onFocusChanged { catFocused = it.isFocused }
                        .clickable { onSelectCategory(cat) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isMixTab) "♥ MY MIX" else cat,
                        color = chipText,
                        fontSize = 11.sp,
                        fontWeight = if (selected || catFocused || isMixTab) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }

        // Sub-kategori MY MIX: ALL (bawaan) + kategori buatan sendiri
        if (isMixSelected) {
            Spacer(Modifier.height(5.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "mix_all") {
                    MixSubChip(
                        label = "ALL",
                        selected = selectedMixCategoryId == 0L,
                        modifier = Modifier.focusRequester(mixSubFocusRequester),
                        onMoveDown = if (channels.isNotEmpty()) focusListFromChips else null,
                        onClick = { onSelectMixCategory(0L) }
                    )
                }
                items(mixCategories, key = { "mix_cat_${it.id}" }) { cat ->
                    MixSubChip(
                        label = cat.name,
                        selected = selectedMixCategoryId == cat.id,
                        onMoveDown = if (channels.isNotEmpty()) focusListFromChips else null,
                        onClick = { onSelectMixCategory(cat.id) }
                    )
                }
                item(key = "mix_manage") {
                    MixSubChip(
                        label = "＋ Kategori",
                        selected = false,
                        isAction = true,
                        onMoveDown = if (channels.isNotEmpty()) focusListFromChips else null,
                        onClick = onManageMixCategories
                    )
                }
            }
        }

        Text(
            text = "◀ Kiri / Merah = Menu  •  0 = ♥ MY MIX  •  tahan OK / * = kategori MIX",
            color = Color(0xFF64748B),
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
        )

        if (channels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedCategory == "MY MIX")
                        if (selectedMixCategoryId == 0L)
                            "Belum ada channel di MY MIX.\nSorot channel dari playlist mana saja lalu tekan 0 / Menu / ♥ untuk menambahkan."
                        else
                            "Kategori ini masih kosong.\nPilih ALL, sorot channel, lalu tahan OK (atau tekan *) untuk memasukkannya ke kategori ini."
                    else
                        "Belum ada channel.\nKlik tombol '+ Playlist' di atas untuk menambah M3U.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(
                state = lazyListState,
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                itemsIndexed(
                    items = channels,
                    key = { _, ch -> ch.id },
                    contentType = { _, _ -> "channel_row" }
                ) { index, channel ->
                    val plSourceName = if (showSourcePlaylistTag) playlistNameMap[channel.playlistId] else null
                    ChannelRowItem(
                        rowModifier = if (index == activeChannelIndex) Modifier.focusRequester(listFocusRequester) else Modifier,
                        channel = channel,
                        sourcePlaylistName = plSourceName,
                        isPlaying = channel.id == playingChannelId,
                        onOkClick = { onChannelOkClick(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) },
                        onOpenMixPicker = { onOpenMixPicker(channel) },
                        onRightKey = onRightKeyToPlayer,
                        onLeftKey = { runCatching { menuBtnFocusRequester.requestFocus() } },
                        onUpAtTop = if (index == 0) {
                            {
                                runCatching {
                                    if (isMixSelected) mixSubFocusRequester.requestFocus()
                                    else categoryFocusRequester.requestFocus()
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRowItem(
    rowModifier: Modifier = Modifier,
    channel: ChannelEntity,
    sourcePlaylistName: String? = null,
    isPlaying: Boolean,
    onOkClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMixPicker: () -> Unit,
    onRightKey: () -> Unit,
    onLeftKey: () -> Unit = {},
    onUpAtTop: (() -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    // OK pendek = putar; OK ditahan = buka pilihan kategori MIX (keduanya dieksekusi saat tombol dilepas)
    // sehingga tahan-OK pada channel yang sedang diputar tidak ikut masuk fullscreen.
    var okLongPressed by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current

    val borderColor = when {
        isFocused -> Color(0xFF38BDF8)
        isPlaying -> primary.copy(alpha = 0.75f)
        else -> Color(0x1FFFFFFF)
    }
    val bgColor = when {
        isFocused -> Color(0xFF1E3A6E)
        isPlaying -> Color(0xFF172544)
        else -> Color(0xFF10182C)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = rowModifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(width = if (isFocused) 2.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(10.dp))
            .onPreviewKeyEvent { event ->
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA -> {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                val repeat = event.nativeKeyEvent.repeatCount
                                if (repeat == 0) okLongPressed = false
                                else if (repeat >= 1) okLongPressed = true
                            }
                            KeyEventType.KeyUp -> {
                                // Aksi dijalankan saat tombol dilepas, supaya dialog yang terbuka
                                // tidak menerima lepasan tombol OK sebagai "klik".
                                val wasLong = okLongPressed
                                okLongPressed = false
                                if (wasLong) onOpenMixPicker() else onOkClick()
                            }
                            else -> Unit
                        }
                        true
                    }
                    Key(android.view.KeyEvent.KEYCODE_STAR), Key.Pound, Key.ButtonX -> {
                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                            onOpenMixPicker()
                        }
                        true
                    }
                    Key.Zero, Key.NumPad0, Key.Menu, Key.Info, Key.Bookmark, Key.ButtonY -> {
                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                            onToggleFavorite()
                        }
                        true
                    }
                    Key.DirectionRight -> {
                        if (event.type == KeyEventType.KeyDown) {
                            onRightKey()
                        }
                        true
                    }
                    // Pintasan ke tombol Menu tanpa harus menekan Atas berkali-kali:
                    // tombol Kiri, atau tombol warna Merah / Biru di remote.
                    Key.DirectionLeft,
                    Key(android.view.KeyEvent.KEYCODE_PROG_RED),
                    Key(android.view.KeyEvent.KEYCODE_PROG_BLUE) -> {
                        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                            onLeftKey()
                        }
                        true
                    }
                    Key.DirectionUp -> {
                        if (event.type == KeyEventType.KeyDown && onUpAtTop != null) {
                            onUpAtTop()
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .onFocusChanged { isFocused = it.isFocused }
            .combinedClickable(
                onClick = { onOkClick() },
                onLongClick = { onOpenMixPicker() }
            )
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = channel.channelNumber.toString().padStart(3, '0'),
            color = if (isFocused) Color(0xFF38BDF8) else if (isPlaying) primary else Color(0xFF94A3B8),
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier.width(30.dp)
        )

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E293B)),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logoUrl.isNotBlank()) {
                val logoReq = remember(channel.logoUrl) {
                    ImageRequest.Builder(context)
                        .data(channel.logoUrl)
                        .size(64, 64)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = logoReq,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Text(
                    text = channel.name.take(2).uppercase(),
                    color = primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = if (isPlaying || isFocused) Color.White else Color(0xFFE2E8F0),
                fontWeight = if (isPlaying || isFocused) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (!sourcePlaylistName.isNullOrBlank())
                    "${channel.groupTitle} • [$sourcePlaylistName]"
                else
                    channel.groupTitle,
                color = if (!sourcePlaylistName.isNullOrBlank()) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isPlaying) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = "Now Playing",
                tint = primary,
                modifier = Modifier
                    .size(18.dp)
                    .padding(end = 4.dp)
            )
        }

        IconButton(
            onClick = onOpenMixPicker,
            modifier = Modifier
                .size(28.dp)
                .focusProperties { canFocus = false }
        ) {
            Icon(
                imageVector = Icons.Default.CreateNewFolder,
                contentDescription = "Kategori MIX",
                tint = Color(0xFF64748B),
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .size(28.dp)
                .focusProperties { canFocus = false }
        ) {
            Icon(
                imageVector = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (channel.isFavorite) Color(0xFFEF4444) else Color(0xFF64748B),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MixSubChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    isAction: Boolean = false,
    onMoveDown: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary

    val bg = when {
        focused -> Color(0xFF38BDF8)
        selected -> primary
        isAction -> Color(0x3338BDF8)
        else -> Color(0xFF162038)
    }
    val fg = when {
        focused || selected -> Color(0xFF070B14)
        isAction -> Color(0xFF7DD3FC)
        else -> Color(0xFFCBD5E1)
    }
    val borderColor = when {
        focused -> Color.White
        selected -> primary
        isAction -> Color(0x6638BDF8)
        else -> Color(0x3394A3B8)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(width = if (focused) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(8.dp))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown && onMoveDown != null) {
                    onMoveDown()
                    true
                } else false
            }
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (selected || focused) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
