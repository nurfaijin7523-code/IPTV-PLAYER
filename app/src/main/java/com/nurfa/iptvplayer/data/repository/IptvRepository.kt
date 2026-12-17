package com.nurfa.iptvplayer.data.repository

import android.content.Context
import android.net.Uri
import android.util.Patterns
import coil.imageLoader
import com.nurfa.iptvplayer.data.local.AppDatabase
import com.nurfa.iptvplayer.data.local.SettingsDataStore
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.EpgProgramEntity
import com.nurfa.iptvplayer.data.model.MixCategoryEntity
import com.nurfa.iptvplayer.data.model.MixItemEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import com.nurfa.iptvplayer.data.parser.M3uParser
import com.nurfa.iptvplayer.data.parser.XmltvParser
import com.nurfa.iptvplayer.data.remote.GithubClient
import com.nurfa.iptvplayer.data.remote.GithubPlaylistFile
import com.nurfa.iptvplayer.data.remote.GithubRepoInfo
import com.nurfa.iptvplayer.data.util.PlaylistUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class IptvRepository(
    private val context: Context,
    private val db: AppDatabase,
    val settings: SettingsDataStore
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val github = GithubClient(httpClient)

    fun observePlaylists(): Flow<List<PlaylistEntity>> = db.playlistDao().observeAll()
    fun observeActivePlaylist(): Flow<PlaylistEntity?> = db.playlistDao().observeActive()
    fun observeChannels(playlistId: Long): Flow<List<ChannelEntity>> =
        db.channelDao().observeByPlaylist(playlistId)
    fun observeAllChannelsAcrossPlaylists(): Flow<List<ChannelEntity>> =
        db.channelDao().observeAllAcrossPlaylists()
    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>> =
        db.channelDao().observeFavorites(playlistId)
    fun observeAllFavoritesAcrossPlaylists(): Flow<List<ChannelEntity>> =
        db.channelDao().observeAllFavoritesAcrossPlaylists()
    fun observeRecentlyWatched(playlistId: Long): Flow<List<ChannelEntity>> =
        db.channelDao().observeRecentlyWatched(playlistId)

    fun observeMixCategories(): Flow<List<MixCategoryEntity>> = db.mixDao().observeCategories()
    fun observeMixItems(): Flow<List<MixItemEntity>> = db.mixDao().observeAllItems()

    private suspend fun insertChannelsChunked(channels: List<ChannelEntity>) {
        channels.chunked(500).forEach { batch ->
            db.channelDao().insertAll(batch)
        }
    }

    suspend fun addRemotePlaylist(
        name: String,
        url: String,
        epgUrl: String = "",
        setActive: Boolean = true
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = PlaylistUrl.normalize(url)
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                "URL playlist harus diawali http:// atau https://"
            }
            require(Patterns.WEB_URL.matcher(cleanUrl).matches()) {
                "Format URL playlist tidak valid"
            }

            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "NurfaIptvPlayer/1.0 (Android)")
                .build()

            val playlistId = db.playlistDao().insert(
                PlaylistEntity(
                    name = name.trim().ifEmpty { "My IPTV Playlist" },
                    sourceUrl = cleanUrl,
                    isLocalFile = false,
                    isActive = false,
                    epgUrl = epgUrl.trim()
                )
            )

            val parsedChannels = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    db.playlistDao().delete(PlaylistEntity(id = playlistId, name = name, sourceUrl = cleanUrl))
                    error("Gagal mengunduh playlist (HTTP ${resp.code})")
                }
                val body = resp.body ?: error("Playlist kosong")
                M3uParser.parseStream(body.byteStream(), playlistId)
            }

            if (parsedChannels.isEmpty()) {
                db.playlistDao().delete(PlaylistEntity(id = playlistId, name = name, sourceUrl = cleanUrl))
                error("Tidak ditemukan channel M3U/M3U8 valid pada URL tersebut")
            }

            insertChannelsChunked(parsedChannels)
            val saved = PlaylistEntity(
                id = playlistId,
                name = name.trim().ifEmpty { "My IPTV Playlist" },
                sourceUrl = cleanUrl,
                isLocalFile = false,
                isActive = setActive,
                channelCount = parsedChannels.size,
                lastUpdated = System.currentTimeMillis(),
                epgUrl = epgUrl.trim()
            )
            db.playlistDao().update(saved)
            if (setActive) {
                db.playlistDao().setActivePlaylist(playlistId)
            }
            if (epgUrl.isNotBlank()) {
                runCatching { syncEpg(epgUrl.trim()) }
            }
            Result.success(saved)
        } catch (t: Throwable) {
            Result.failure(Exception(t.message ?: "Terjadi kesalahan saat memuat playlist"))
        }
    }

    suspend fun importLocalPlaylist(
        name: String,
        uri: Uri,
        setActive: Boolean = true
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        try {
            val playlistId = db.playlistDao().insert(
                PlaylistEntity(
                    name = name.trim().ifEmpty { "Local M3U Playlist" },
                    sourceUrl = uri.toString(),
                    isLocalFile = true,
                    isActive = false
                )
            )
            val parsed = context.contentResolver.openInputStream(uri)?.use { stream ->
                M3uParser.parseStream(stream, playlistId)
            } ?: error("Tidak dapat membaca file lokal")

            if (parsed.isEmpty()) {
                db.playlistDao().delete(
                    PlaylistEntity(id = playlistId, name = name, sourceUrl = uri.toString(), isLocalFile = true)
                )
                error("File M3U tidak berisi daftar channel yang valid")
            }

            insertChannelsChunked(parsed)
            val saved = PlaylistEntity(
                id = playlistId,
                name = name.trim().ifEmpty { "Local M3U Playlist" },
                sourceUrl = uri.toString(),
                isLocalFile = true,
                isActive = setActive,
                channelCount = parsed.size,
                lastUpdated = System.currentTimeMillis()
            )
            db.playlistDao().update(saved)
            if (setActive) {
                db.playlistDao().setActivePlaylist(playlistId)
            }
            Result.success(saved)
        } catch (t: Throwable) {
            Result.failure(Exception(t.message ?: "Gagal mengimpor file M3U"))
        }
    }

    suspend fun refreshPlaylist(playlist: PlaylistEntity): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val oldFavorites = db.channelDao().getFavoriteStreamUrls(playlist.id).toSet()
            val newChannels = if (playlist.isLocalFile) {
                val uri = Uri.parse(playlist.sourceUrl)
                context.contentResolver.openInputStream(uri)?.use {
                    M3uParser.parseStream(it, playlist.id, oldFavorites)
                } ?: error("File lokal tidak lagi tersedia")
            } else {
                val req = Request.Builder()
                    .url(playlist.sourceUrl)
                    .header("User-Agent", "NurfaIptvPlayer/1.0 (Android)")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Respon kosong")
                    M3uParser.parseStream(body.byteStream(), playlist.id, oldFavorites)
                }
            }

            require(newChannels.isNotEmpty()) { "Playlist hasil refresh kosong" }
            db.channelDao().deleteByPlaylist(playlist.id)
            insertChannelsChunked(newChannels)
            db.playlistDao().update(
                playlist.copy(
                    channelCount = newChannels.size,
                    lastUpdated = System.currentTimeMillis()
                )
            )
            if (playlist.epgUrl.isNotBlank()) {
                runCatching { syncEpg(playlist.epgUrl) }
            }
            Result.success(newChannels.size)
        } catch (t: Throwable) {
            Result.failure(Exception(t.message ?: "Gagal memperbarui playlist"))
        }
    }

    suspend fun updatePlaylistMeta(playlist: PlaylistEntity, newName: String, newUrl: String, newEpg: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                db.playlistDao().update(
                    playlist.copy(
                        name = newName.trim().ifEmpty { playlist.name },
                        sourceUrl = if (playlist.isLocalFile) playlist.sourceUrl else PlaylistUrl.normalize(newUrl).ifEmpty { playlist.sourceUrl },
                        epgUrl = newEpg.trim()
                    )
                )
            }
        }
    }

    suspend fun setActivePlaylist(id: Long) = withContext(Dispatchers.IO) {
        runCatching { db.playlistDao().setActivePlaylist(id) }
    }

    suspend fun deletePlaylist(playlist: PlaylistEntity) = withContext(Dispatchers.IO) {
        runCatching { db.playlistDao().delete(playlist) }
    }

    suspend fun toggleFavorite(channel: ChannelEntity) = withContext(Dispatchers.IO) {
        runCatching {
            db.channelDao().updateFavorite(channel.id, !channel.isFavorite)
            // Dihapus dari MY MIX (ALL) berarti ikut keluar dari semua kategori MIX.
            if (channel.isFavorite) {
                db.mixDao().deleteItemsByStreamUrl(channel.streamUrl)
            }
        }
    }

    // ---------------------------------------------------------------- MY MIX kategori

    suspend fun createMixCategory(name: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim().take(30)
            require(clean.isNotEmpty()) { "Nama kategori tidak boleh kosong" }
            require(!clean.equals("ALL", ignoreCase = true) && !clean.equals("SEMUA", ignoreCase = true)) {
                "Nama '$clean' sudah dipakai kategori bawaan"
            }
            require(db.mixDao().countByName(clean) == 0) { "Kategori '$clean' sudah ada" }
            db.mixDao().insertCategory(
                MixCategoryEntity(name = clean, sortOrder = db.mixDao().maxSortOrder() + 1)
            )
        }
    }

    suspend fun renameMixCategory(id: Long, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim().take(30)
            require(clean.isNotEmpty()) { "Nama kategori tidak boleh kosong" }
            require(!clean.equals("ALL", ignoreCase = true) && !clean.equals("SEMUA", ignoreCase = true)) {
                "Nama '$clean' sudah dipakai kategori bawaan"
            }
            require(db.mixDao().countByNameExcluding(clean, id) == 0) { "Kategori '$clean' sudah ada" }
            db.mixDao().renameCategory(id, clean)
        }
    }

    suspend fun deleteMixCategory(id: Long) = withContext(Dispatchers.IO) {
        runCatching { db.mixDao().deleteCategory(id) }
    }

    /** Menambah / mengeluarkan channel dari sebuah kategori MIX. Menambah otomatis memasukkan channel ke MY MIX (ALL). */
    suspend fun setChannelInMixCategory(channel: ChannelEntity, categoryId: Long, add: Boolean) =
        withContext(Dispatchers.IO) {
            runCatching {
                if (add) {
                    db.channelDao().updateFavorite(channel.id, true)
                    db.mixDao().insertItem(MixItemEntity(categoryId = categoryId, streamUrl = channel.streamUrl))
                } else {
                    db.mixDao().deleteItem(categoryId, channel.streamUrl)
                }
            }
        }

    // ---------------------------------------------------------------- GitHub

    private fun friendly(t: Throwable): Exception =
        Exception(t.message ?: "Terjadi kesalahan saat menghubungi GitHub")

    suspend fun githubListRepos(owner: String): Result<List<GithubRepoInfo>> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(github.listRepos(owner))
            } catch (t: Throwable) {
                Result.failure(friendly(t))
            }
        }

    suspend fun githubFindPlaylists(
        owner: String,
        repo: String,
        branch: String?
    ): Result<List<GithubPlaylistFile>> = withContext(Dispatchers.IO) {
        try {
            Result.success(github.findPlaylistFiles(owner, repo, branch))
        } catch (t: Throwable) {
            Result.failure(friendly(t))
        }
    }

    suspend fun markChannelWatched(channelId: Long) = withContext(Dispatchers.IO) {
        runCatching {
            db.channelDao().updateLastWatched(channelId, System.currentTimeMillis())
            settings.setLastChannelId(channelId)
        }
    }

    suspend fun getChannelById(id: Long): ChannelEntity? = withContext(Dispatchers.IO) {
        runCatching { db.channelDao().getById(id) }.getOrNull()
    }

    suspend fun syncEpg(epgUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val clean = epgUrl.trim()
            require(clean.startsWith("http://") || clean.startsWith("https://")) {
                "URL EPG tidak valid"
            }
            val req = Request.Builder().url(clean).build()
            val programs = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("EPG kosong")
                XmltvParser.parse(body.byteStream())
            }
            db.epgDao().clearAll()
            programs.chunked(500).forEach { batch ->
                db.epgDao().insertAll(batch)
            }
            Result.success(programs.size)
        } catch (t: Throwable) {
            Result.failure(Exception(t.message ?: "Gagal memuat EPG"))
        }
    }

    suspend fun getEpgForChannel(tvgId: String): Pair<EpgProgramEntity?, EpgProgramEntity?> =
        withContext(Dispatchers.IO) {
            if (tvgId.isBlank()) return@withContext null to null
            runCatching {
                val list = db.epgDao().getCurrentAndNext(tvgId, System.currentTimeMillis())
                val current = list.firstOrNull { it.startTime <= System.currentTimeMillis() }
                val next = list.firstOrNull { it.startTime > System.currentTimeMillis() }
                current to next
            }.getOrDefault(null to null)
        }

    fun clearImageCache() {
        runCatching {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
    }
}
