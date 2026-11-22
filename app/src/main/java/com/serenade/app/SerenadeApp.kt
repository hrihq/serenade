package com.serenade.app

import android.app.Application
import com.serenade.app.data.LibraryStore
import com.serenade.app.data.StreamResolver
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
    lateinit var offline: com.serenade.app.data.OfflineStore
        private set
    lateinit var effects: com.serenade.app.playback.AudioEffects
        private set
    lateinit var engine: PlaybackEngine
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var social: com.serenade.app.data.SocialStore
        private set

    override fun onCreate() {
        super.onCreate()
        StreamResolver.init()
        YouTubeSession.load(this)
        com.serenade.app.data.SpotifySession.load(this)
        com.serenade.app.data.NetEase.init(this)
        library = LibraryStore(this)
        offline = com.serenade.app.data.OfflineStore(this)
        effects = com.serenade.app.playback.AudioEffects(this)
        engine = PlaybackEngine(this, library, offline, effects)
        social = com.serenade.app.data.SocialStore(this, engine)

        // Cek pembaruan otomatis (maks 1x/24 jam) → notifikasi bila ada versi baru.
        appScope.launch {
            delay(4000) // biar tidak berebut dengan startup
            runCatching {
                val status = com.serenade.app.data.OtaChecker.autoCheck(this@SerenadeApp)
                if (status is com.serenade.app.data.OtaChecker.Status.UpdateAvailable) {
                    com.serenade.app.data.OtaNotifier.notifyUpdate(this@SerenadeApp, status)
                }
            }
        }

        // Sinkronisasi widget home screen: tick 450ms saat memutar,
        // 5 detik saat idle — dan hanya bila ada widget terpasang.
        appScope.launch {
            while (true) {
                if (com.serenade.app.widget.WidgetUpdater.hasWidgets(this@SerenadeApp)) {
                    com.serenade.app.widget.WidgetUpdater.updateAll(this@SerenadeApp)
                }
                delay(if (engine.isPlaying.value) 450 else 5000)
            }
        }
    }
}
