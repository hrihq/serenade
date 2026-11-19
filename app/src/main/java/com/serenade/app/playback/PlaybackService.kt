package com.serenade.app.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.serenade.app.SerenadeApp
import com.serenade.app.MainActivity

/**
 * Service media playback: membungkus ExoPlayer milik [PlaybackEngine] dengan
 * MediaSession → notifikasi media + kontrol lockscreen / Bluetooth otomatis.
 *
 * Di-start dengan startService() biasa dari foreground (lihat PlaybackEngine).
 * MediaSessionService memanggil startForeground() sendiri saat notifikasi
 * media diposting — yaitu ketika playback benar-benar aktif.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val engine = (application as SerenadeApp).engine
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, engine.player)
            .setSessionActivity(pending)
            .setBitmapLoader(CoilBitmapLoader(this))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        super.onDestroy()
    }
}