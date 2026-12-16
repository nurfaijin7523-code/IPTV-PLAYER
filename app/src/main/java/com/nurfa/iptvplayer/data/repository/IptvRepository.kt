package com.nurfa.iptvplayer.data.repository

import android.content.Context
import android.net.Uri
import android.util.Patterns
import coil.imageLoader
import com.nurfa.iptvplayer.data.local.AppDatabase
import com.nurfa.iptvplayer.data.local.SettingsDataStore
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.EpgProgramEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import com.nurfa.iptvplayer.data.parser.M3uParser
import com.nurfa.iptvplayer.data.parser.XmltvParser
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
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun observePlaylists(): Flow<List<PlaylistEntity>> = db.playlistDao().observeAll()
    fun observeActivePlaylist(): Flow<PlaylistEntity?> = db.playlistDao().observeActive()
    fun observeChannels(playlistId: Long): Flow<List<ChannelEntity>> =
        db.channelDao().observeByPlaylist(playlistId)
    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>> =
        db.channelDao().observeFavorites(playlistId)
    fun observeRecentlyWatched(playlistId: Long): Flow<List<ChannelEntity>> =
        db.channelDao().observeRecentlyWatched(playlistId)

    suspend fun addRemotePlaylist(
        name: String,
        url: String,
        epgUrl: String = "",
        setActive: Boolean = true
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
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

            db.channelDao().insertAll(parsedChannels)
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
            saved
        }
    }

    suspend fun importLocalPlaylist(
        name: String,
        uri: Uri,
        setActive: Boolean = true
    ): Result<PlaylistEntity> = withContext(Dispatchers.IO) {
        runCatching {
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

            db.channelDao().insertAll(parsed)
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
            saved
        }
    }

    suspend fun refreshPlaylist(playlist: PlaylistEntity): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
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
            db.channelDao().insertAll(newChannels)
            db.playlistDao().update(
                playlist.copy(
                    channelCount = newChannels.size,
                    lastUpdated = System.currentTimeMillis()
                )
            )
            if (playlist.epgUrl.isNotBlank()) {
                runCatching { syncEpg(playlist.epgUrl) }
            }
            newChannels.size
        }
    }

    suspend fun updatePlaylistMeta(playlist: PlaylistEntity, newName: String, newUrl: String, newEpg: String) {
        withContext(Dispatchers.IO) {
            db.playlistDao().update(
                playlist.copy(
                    name = newName.trim().ifEmpty { playlist.name },
                    sourceUrl = if (playlist.isLocalFile) playlist.sourceUrl else newUrl.trim().ifEmpty { playlist.sourceUrl },
                    epgUrl = newEpg.trim()
                )
            )
        }
    }

    suspend fun setActivePlaylist(id: Long) = withContext(Dispatchers.IO) {
        db.playlistDao().setActivePlaylist(id)
    }

    suspend fun deletePlaylist(playlist: PlaylistEntity) = withContext(Dispatchers.IO) {
        db.playlistDao().delete(playlist)
    }

    suspend fun toggleFavorite(channel: ChannelEntity) = withContext(Dispatchers.IO) {
        db.channelDao().updateFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun markChannelWatched(channelId: Long) = withContext(Dispatchers.IO) {
        db.channelDao().updateLastWatched(channelId, System.currentTimeMillis())
        settings.setLastChannelId(channelId)
    }

    suspend fun getChannelById(id: Long): ChannelEntity? = withContext(Dispatchers.IO) {
        db.channelDao().getById(id)
    }

    suspend fun syncEpg(epgUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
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
            if (programs.isNotEmpty()) {
                db.epgDao().insertAll(programs)
            }
            programs.size
        }
    }

    suspend fun getEpgForChannel(tvgId: String): Pair<EpgProgramEntity?, EpgProgramEntity?> =
        withContext(Dispatchers.IO) {
            if (tvgId.isBlank()) return@withContext null to null
            val list = db.epgDao().getCurrentAndNext(tvgId, System.currentTimeMillis())
            val current = list.firstOrNull { it.startTime <= System.currentTimeMillis() }
            val next = list.firstOrNull { it.startTime > System.currentTimeMillis() }
            current to next
        }

    fun clearImageCache() {
        context.imageLoader.memoryCache?.clear()
        context.imageLoader.diskCache?.clear()
    }
}
