package com.serenade.app

import android.app.Application
import com.serenade.app.data.LibraryStore
import com.serenade.app.data.StreamResolver
import com.serenade.app.data.YouTubeSession
import com.serenade.app.playback.PlaybackEngine

class SerenadeApp : Application() {
    lateinit var library: LibraryStore
        private set
    lateinit var engine: PlaybackEngine
        private set

    override fun onCreate() {
        super.onCreate()
        StreamResolver.init()
        YouTubeSession.load(this)
        library = LibraryStore(this)
        engine = PlaybackEngine(this, library)
    }
}