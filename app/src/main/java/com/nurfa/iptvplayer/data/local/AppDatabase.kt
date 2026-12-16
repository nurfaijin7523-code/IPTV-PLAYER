package com.nurfa.iptvplayer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.EpgProgramEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity

@Database(
    entities = [PlaylistEntity::class, ChannelEntity::class, EpgProgramEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun channelDao(): ChannelDao
    abstract fun epgDao(): EpgDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nurfa_iptv_player.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
