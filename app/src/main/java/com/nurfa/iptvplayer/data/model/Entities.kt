package com.nurfa.iptvplayer.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceUrl: String,
    val isLocalFile: Boolean = false,
    val isActive: Boolean = false,
    val channelCount: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val epgUrl: String = ""
)

@Entity(
    tableName = "channels",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("playlistId"),
        Index("groupTitle"),
        Index("isFavorite"),
        Index("lastWatchedAt")
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val channelNumber: Int,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val groupTitle: String = "UNCATEGORIZED",
    val tvgId: String = "",
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long = 0L
)

@Entity(
    tableName = "epg_programs",
    indices = [Index("channelTvgId"), Index("startTime"), Index("endTime")]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelTvgId: String,
    val title: String,
    val description: String = "",
    val startTime: Long,
    val endTime: Long
)
