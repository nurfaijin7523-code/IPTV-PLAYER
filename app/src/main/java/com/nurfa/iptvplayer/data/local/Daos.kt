package com.nurfa.iptvplayer.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.EpgProgramEntity
import com.nurfa.iptvplayer.data.model.MixCategoryEntity
import com.nurfa.iptvplayer.data.model.MixItemEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY isActive DESC, lastUpdated DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveOnce(): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Delete
    suspend fun delete(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET isActive = 0")
    suspend fun clearActiveFlags()

    @Transaction
    suspend fun setActivePlaylist(id: Long) {
        clearActiveFlags()
        markActive(id)
    }

    @Query("UPDATE playlists SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE playlistId = :playlistId ORDER BY channelNumber ASC")
    fun observeByPlaylist(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels ORDER BY playlistId ASC, channelNumber ASC")
    fun observeAllAcrossPlaylists(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND isFavorite = 1 ORDER BY channelNumber ASC")
    fun observeFavorites(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 ORDER BY playlistId ASC, channelNumber ASC")
    fun observeAllFavoritesAcrossPlaylists(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND lastWatchedAt > 0 ORDER BY lastWatchedAt DESC LIMIT 20")
    fun observeRecentlyWatched(playlistId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ChannelEntity?

    @Query("SELECT streamUrl FROM channels WHERE playlistId = :playlistId AND isFavorite = 1")
    suspend fun getFavoriteStreamUrls(playlistId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: Long)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun updateFavorite(channelId: Long, isFavorite: Boolean)

    @Query("UPDATE channels SET lastWatchedAt = :timestamp WHERE id = :channelId")
    suspend fun updateLastWatched(channelId: Long, timestamp: Long)
}

@Dao
interface EpgDao {
    @Query("SELECT * FROM epg_programs WHERE channelTvgId = :tvgId AND endTime >= :now ORDER BY startTime ASC LIMIT 2")
    suspend fun getCurrentAndNext(tvgId: String, now: Long): List<EpgProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs")
    suspend fun clearAll()
}

@Dao
interface MixDao {
    @Query("SELECT * FROM mix_categories ORDER BY sortOrder ASC, id ASC")
    fun observeCategories(): Flow<List<MixCategoryEntity>>

    @Query("SELECT * FROM mix_items")
    fun observeAllItems(): Flow<List<MixItemEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: MixCategoryEntity): Long

    @Query("SELECT COUNT(*) FROM mix_categories WHERE name = :name COLLATE NOCASE")
    suspend fun countByName(name: String): Int

    @Query("SELECT COUNT(*) FROM mix_categories WHERE name = :name COLLATE NOCASE AND id != :excludeId")
    suspend fun countByNameExcluding(name: String, excludeId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM mix_categories")
    suspend fun maxSortOrder(): Int

    @Query("UPDATE mix_categories SET name = :name WHERE id = :id")
    suspend fun renameCategory(id: Long, name: String)

    @Query("DELETE FROM mix_categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItem(item: MixItemEntity)

    @Query("DELETE FROM mix_items WHERE categoryId = :categoryId AND streamUrl = :streamUrl")
    suspend fun deleteItem(categoryId: Long, streamUrl: String)

    @Query("DELETE FROM mix_items WHERE streamUrl = :streamUrl")
    suspend fun deleteItemsByStreamUrl(streamUrl: String)
}
