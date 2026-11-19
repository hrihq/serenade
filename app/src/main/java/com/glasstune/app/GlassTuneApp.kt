package com.glasstune.app

import android.app.Application
import com.glasstune.app.data.LibraryStore
import com.glasstune.app.data.StreamResolver
import com.glasstune.app.playback.PlaybackEngine

class GlassTuneApp : Application() {
    lateinit var library: LibraryStore
        private set
    lateinit var engine: PlaybackEngine
        private set

    override fun onCreate() {
        super.onCreate()
        StreamResolver.init()
        library = LibraryStore(this)
        engine = PlaybackEngine(this, library)
    }
}