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
import kotlinx.coroutines.delay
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

        // Sinkronisasi widget home screen: tick 1 detik saat memutar,
        // 5 detik saat idle — dan hanya bila ada widget terpasang.
        appScope.launch {
            while (true) {
                if (com.serenade.app.widget.WidgetUpdater.hasWidgets(this@SerenadeApp)) {
                    com.serenade.app.widget.WidgetUpdater.updateAll(this@SerenadeApp)
                }
                delay(if (engine.isPlaying.value) 1000 else 5000)
            }
        }

        // Refresh token Google diam-diam saat buka app (access token ~1 jam).
        appScope.launch {
            val st = YouTubeSession.state.value
            val rt = st.refreshToken
            if (rt != null) {
                runCatching {
                    val t = TvAuth.refresh(rt)
                    YouTubeSession.saveTokens(this@SerenadeApp, t.accessToken, t.refreshToken)
                }
            } else if (st.accountEmail.isNotBlank()) {
                // Login via Authorization API: refresh diam-diam bila sudah izin.
                runCatching {
                    val client = com.google.android.gms.auth.api.identity.Identity
                        .getAuthorizationClient(this@SerenadeApp)
                    val req = com.google.android.gms.auth.api.identity.AuthorizationRequest.builder()
                        .setRequestedScopes(
                            listOf(com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/youtube")),
                        )
                        .build()
                    val result = com.google.android.gms.tasks.Tasks.await(client.authorize(req))
                    if (!result.hasResolution() && !result.accessToken.isNullOrBlank()) {
                        YouTubeSession.saveTokens(this@SerenadeApp, result.accessToken!!, null)
                    }
                }
            }
        }
    }
}