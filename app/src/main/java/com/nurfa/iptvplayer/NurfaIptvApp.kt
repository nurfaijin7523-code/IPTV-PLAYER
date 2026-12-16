package com.nurfa.iptvplayer

import android.app.Application
import com.nurfa.iptvplayer.data.local.AppDatabase
import com.nurfa.iptvplayer.data.local.SettingsDataStore
import com.nurfa.iptvplayer.data.repository.IptvRepository

class NurfaIptvApp : Application() {
    val database by lazy { AppDatabase.getInstance(this) }
    val settings by lazy { SettingsDataStore(this) }
    val repository by lazy { IptvRepository(this, database, settings) }
}
