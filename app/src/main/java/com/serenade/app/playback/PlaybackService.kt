package com.serenade.app.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.serenade.app.R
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

        // Promosikan ke foreground SEKARANG dengan notifikasi placeholder di
        // ID/channel yang sama dengan media3 (1001 / default_channel_id).
        // Tanpa ini, saat app ditinggal ketika stream masih buffering, service
        // belum foreground → bisa dibunuh sistem → lagu berhenti sendiri.
        // media3 mengganti notifikasi ini dengan notifikasi media asli saat
        // playback aktif (ID sama, jadi tidak dobel).
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID,
                "Pemutaran media",
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val placeholder = NotificationCompat.Builder(this, DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Serenade")
            .setContentText("Menyiapkan musik…")
            .setOngoing(true)
            .setSilent(true)
            .build()
        runCatching {
            ServiceCompat.startForeground(
                this,
                DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
                placeholder,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        }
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