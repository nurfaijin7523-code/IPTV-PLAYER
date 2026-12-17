package com.nurfa.iptvplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nurfa.iptvplayer.data.remote.GithubRepoInfo
import com.nurfa.iptvplayer.ui.GithubBrowserState
import com.nurfa.iptvplayer.ui.screens.TvActionButton

@Composable
private fun GithubRow(
    title: String,
    subtitle: String?,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    leadingTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) Color(0xFF1E3A6E) else Color(0xFF10182C))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color(0xFF38BDF8) else Color(0x1FFFFFFF),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Icon(leadingIcon, contentDescription = null, tint = leadingTint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Download playlist dari GitHub:
 *  1. ketik username (mis. "nurfa") atau "user/repo" atau tempel link github.com
 *  2. kalau hanya username -> pilih repository dari daftar
 *  3. centang file .m3u / .m3u8 yang mau di-download -> otomatis jadi playlist
 */
@Composable
fun GithubDownloadDialog(
    state: GithubBrowserState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPickRepo: (GithubRepoInfo) -> Unit,
    onToggleFile: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val keyboard = LocalSoftwareKeyboardController.current
    val queryFocus = remember { FocusRequester() }
    val firstRowFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { queryFocus.requestFocus() }
    }

    // Setelah daftar repo / file muncul, pindahkan fokus ke item pertama agar langsung bisa dipilih dengan remote.
    val listKey = state.repos.size * 1000 + state.files.size + (if (state.selectedRepo != null) 1 else 0)
    LaunchedEffect(listKey) {
        if (state.repos.isNotEmpty() || state.files.isNotEmpty()) {
            kotlinx.coroutines.delay(150)
            runCatching { firstRowFocus.requestFocus() }
        }
    }

    val doSearch = {
        keyboard?.hide()
        onSearch()
    }

    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF38BDF8),
        unfocusedBorderColor = Color(0xFF475569),
        focusedContainerColor = Color(0xFF162442),
        unfocusedContainerColor = Color(0xFF0D1526),
        focusedLabelColor = Color(0xFF38BDF8),
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    val selectedCount = state.selectedPaths.size

    AlertDialog(
        onDismissRequest = { if (!state.isDownloading) onDismiss() },
        containerColor = Color(0xFF0E1526),
        title = { Text("Download Playlist dari GitHub", color = primary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        label = { Text("Username atau user/repo") },
                        placeholder = { Text("mis. nurfa  atau  nurfa/iptv", fontSize = 12.sp) },
                        singleLine = true,
                        colors = tfColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(queryFocus)
                    )
                    TvActionButton(
                        text = "Cari",
                        icon = Icons.Default.Search,
                        isPrimary = true,
                        enabled = state.query.isNotBlank() && !state.isLoading && !state.isDownloading,
                        onClick = { doSearch() }
                    )
                }

                if (state.isLoading || state.isDownloading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isDownloading) "Mengunduh playlist..." else "Menghubungi GitHub...",
                            color = primary,
                            fontSize = 12.sp
                        )
                    }
                }

                state.error?.let {
                    Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp)
                }

                if (state.selectedRepo == null && state.repos.isNotEmpty()) {
                    Text(
                        "${state.repos.size} repository — pilih salah satu:",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.heightIn(max = 240.dp)
                    ) {
                        itemsIndexed(state.repos, key = { _, r -> r.fullName }) { idx, r ->
                            GithubRow(
                                title = r.fullName,
                                subtitle = r.description.ifBlank { null },
                                leadingIcon = Icons.Default.Folder,
                                leadingTint = primary,
                                modifier = if (idx == 0) Modifier.focusRequester(firstRowFocus) else Modifier,
                                onClick = { onPickRepo(r) }
                            )
                        }
                    }
                }

                if (state.selectedRepo != null && state.files.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${state.selectedRepo} • ${state.files.size} playlist",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.files.size > 1) {
                            TvActionButton(
                                text = if (selectedCount == state.files.size) "Batal semua" else "Pilih semua",
                                isPrimary = false,
                                onClick = onToggleSelectAll
                            )
                        }
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.heightIn(max = 220.dp)
                    ) {
                        itemsIndexed(state.files, key = { _, f -> f.path }) { idx, f ->
                            val checked = f.path in state.selectedPaths
                            GithubRow(
                                title = f.path,
                                subtitle = if (f.sizeBytes > 0) "${(f.sizeBytes / 1024).coerceAtLeast(1)} KB" else null,
                                leadingIcon = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                leadingTint = if (checked) primary else Color(0xFF64748B),
                                modifier = if (idx == 0) Modifier.focusRequester(firstRowFocus) else Modifier,
                                onClick = { onToggleFile(f.path) }
                            )
                        }
                    }
                }

                if (state.repos.isEmpty() && state.selectedRepo == null && !state.isLoading && state.error == null) {
                    Text(
                        text = "Tips: cukup ketik username GitHub Anda (sekali saja, akan diingat). " +
                            "Aplikasi menampilkan repository Anda, lalu pilih file .m3u yang ingin di-download — " +
                            "tanpa mengetik URL panjang.",
                        color = Color(0xFF64748B),
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            TvActionButton(
                text = if (selectedCount > 0) "Download ($selectedCount)" else "Download",
                icon = Icons.Default.CloudDownload,
                isPrimary = true,
                enabled = selectedCount > 0 && !state.isDownloading && !state.isLoading,
                onClick = onDownload
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.selectedRepo != null && state.cameFromRepoList) {
                    TvActionButton(
                        text = "Kembali",
                        isPrimary = false,
                        enabled = !state.isDownloading,
                        onClick = onBack
                    )
                }
                TvActionButton(
                    text = "Tutup",
                    isPrimary = false,
                    enabled = !state.isDownloading,
                    onClick = onDismiss
                )
            }
        }
    )
}
