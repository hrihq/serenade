package com.serenade.app

import android.app.Application
import com.serenade.app.data.LibraryStore
import com.serenade.app.data.StreamResolver
import com.serenade.app.data.TvAuth
import com.serenade.app.data.YouTubeSession
import com.serenade.app.playback.PlaybackEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SerenadeApp : Application() {
    lateinit var library: LibraryStore
        private set
    lateinit var engine: PlaybackEngine
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        StreamResolver.init()
        YouTubeSession.load(this)
        library = LibraryStore(this)
        engine = PlaybackEngine(this, library)
        // Refresh token Google diam-diam saat buka app (access token ~1 jam).
        appScope.launch {
            val rt = YouTubeSession.state.value.refreshToken ?: return@launch
            runCatching {
                val t = TvAuth.refresh(rt)
                YouTubeSession.saveTokens(this@SerenadeApp, t.accessToken, t.refreshToken)
            }
        }
    }
}