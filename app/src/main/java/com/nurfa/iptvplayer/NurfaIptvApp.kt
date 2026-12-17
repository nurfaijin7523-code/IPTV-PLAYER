package com.nurfa.iptvplayer

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.nurfa.iptvplayer.data.local.AppDatabase
import com.nurfa.iptvplayer.data.local.SettingsDataStore
import com.nurfa.iptvplayer.data.repository.IptvRepository

class NurfaIptvApp : Application(), ImageLoaderFactory {
    val database by lazy { AppDatabase.getInstance(this) }
    val settings by lazy { SettingsDataStore(this) }
    val repository by lazy { IptvRepository(this, database, settings) }

    override fun onCreate() {
        super.onCreate()
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("NurfaIptvCrash", "Uncaught exception on ${thread.name}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .allowHardware(false)
            .allowRgb565(true)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.10)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("channel_logos"))
                    .maxSizeBytes(24L * 1024 * 1024)
                    .build()
            }
            .build()
    }
}
