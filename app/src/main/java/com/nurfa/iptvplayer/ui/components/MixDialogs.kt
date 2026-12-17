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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.MixCategoryEntity
import com.nurfa.iptvplayer.data.model.MixItemEntity
import com.nurfa.iptvplayer.ui.screens.TvActionButton

@Composable
private fun mixTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color(0xFF38BDF8),
    unfocusedBorderColor = Color(0xFF475569),
    focusedContainerColor = Color(0xFF162442),
    unfocusedContainerColor = Color(0xFF0D1526),
    focusedLabelColor = Color(0xFF38BDF8),
    unfocusedLabelColor = Color(0xFF94A3B8)
)

@Composable
private fun MixCheckRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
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
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (checked) primary else Color(0xFF64748B),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (checked || focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Dialog "Atur MY MIX" untuk satu channel: centang ALL / kategori mana saja yang memuat channel ini.
 * Kategori baru dibuat lewat menu ＋ Kategori (bukan dari dialog ini).
 */
@Composable
fun MixPickerDialog(
    channel: ChannelEntity,
    isInMix: Boolean,
    categories: List<MixCategoryEntity>,
    items: List<MixItemEntity>,
    onToggleMix: () -> Unit,
    onToggleCategory: (MixCategoryEntity, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { firstFocus.requestFocus() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1526),
        title = {
            Column {
                Text("Atur MY MIX", color = primary, fontWeight = FontWeight.Bold)
                Text(
                    text = channel.name,
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                MixCheckRow(
                    label = "♥ ALL (semua channel MY MIX)",
                    checked = isInMix,
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = onToggleMix
                )
                if (categories.isEmpty()) {
                    Text(
                        "Belum ada kategori. Buat dulu lewat tombol ＋ Kategori di baris MY MIX.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                categories.forEach { cat ->
                    val inCategory = items.any { it.categoryId == cat.id && it.streamUrl == channel.streamUrl }
                    MixCheckRow(
                        label = cat.name,
                        checked = inCategory,
                        onClick = { onToggleCategory(cat, !inCategory) }
                    )
                }
            }
        },
        confirmButton = {
            TvActionButton(text = "Selesai", isPrimary = true, onClick = onDismiss)
        }
    )
}

/** Dialog "Kelola Kategori MY MIX": tambah, ganti nama, hapus. */
@Composable
fun MixManagerDialog(
    categories: List<MixCategoryEntity>,
    items: List<MixItemEntity>,
    onCreate: (String, (String?) -> Unit) -> Unit,
    onRename: (Long, String, (String?) -> Unit) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val keyboard = LocalSoftwareKeyboardController.current
    val firstFocus = remember { FocusRequester() }
    var newName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var editingId by remember { mutableStateOf<Long?>(null) }
    var editText by remember { mutableStateOf("") }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { firstFocus.requestFocus() }
    }

    val submitNew = {
        keyboard?.hide()
        if (newName.isNotBlank()) {
            onCreate(newName) { err ->
                error = err
                if (err == null) newName = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1526),
        title = { Text("Kategori MY MIX", color = primary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = {
                            newName = it
                            error = null
                        },
                        label = { Text("Nama kategori baru (mis. News)") },
                        singleLine = true,
                        colors = mixTextFieldColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitNew() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(firstFocus)
                    )
                    TvActionButton(
                        text = "Tambah",
                        isPrimary = true,
                        enabled = newName.isNotBlank(),
                        onClick = { submitNew() }
                    )
                }
                error?.let { Text(it, color = Color(0xFFFCA5A5), fontSize = 12.sp) }

                Text(
                    text = "ALL = semua channel MY MIX (bawaan, tidak bisa dihapus)",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )

                categories.forEach { cat ->
                    val count = items.count { it.categoryId == cat.id }
                    if (editingId == cat.id) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = editText,
                                onValueChange = {
                                    editText = it
                                    error = null
                                },
                                label = { Text("Nama baru") },
                                singleLine = true,
                                colors = mixTextFieldColors(),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                                modifier = Modifier.weight(1f)
                            )
                            TvActionButton(
                                text = "Simpan",
                                isPrimary = true,
                                onClick = {
                                    keyboard?.hide()
                                    onRename(cat.id, editText) { err ->
                                        error = err
                                        if (err == null) editingId = null
                                    }
                                }
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF10182C))
                                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    cat.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("$count channel", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            }
                            TvActionButton(
                                text = "",
                                icon = Icons.Default.Edit,
                                isPrimary = false,
                                onClick = {
                                    editingId = cat.id
                                    editText = cat.name
                                    pendingDeleteId = null
                                    error = null
                                }
                            )
                            if (pendingDeleteId == cat.id) {
                                TvActionButton(
                                    text = "Yakin hapus?",
                                    isPrimary = false,
                                    isDanger = true,
                                    onClick = {
                                        onDelete(cat.id)
                                        pendingDeleteId = null
                                    }
                                )
                            } else {
                                TvActionButton(
                                    text = "",
                                    icon = Icons.Default.Delete,
                                    isPrimary = false,
                                    isDanger = true,
                                    onClick = { pendingDeleteId = cat.id }
                                )
                            }
                        }
                    }
                }

                if (categories.isEmpty()) {
                    Text(
                        "Belum ada kategori buatan sendiri.",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = "Menghapus kategori tidak menghapus channel-nya, hanya mengeluarkannya dari kategori.",
                    color = Color(0xFF64748B),
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = {
            TvActionButton(text = "Selesai", isPrimary = true, onClick = onDismiss)
        }
    )
}
