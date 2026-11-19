package com.serenade.app.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.support.v4.media.session.PlaybackStateCompat
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media.session.MediaButtonReceiver
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import coil.Coil
import coil.request.ImageRequest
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

    /**
     * Notifikasi media dibangun sendiri (judul/artis/artwork + tombol
     * prev/play-pause/next). Default media3 ternyata tidak mengganti
     * notifikasi placeholder di perangkat tertentu — dengan override ini
     * notifikasi SELALU mengikuti lagu yang sedang diputar.
     */
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        val player = session.player
        val nm = NotificationManagerCompat.from(this)
        val notifId = DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID
        if (player.mediaItemCount == 0) {
            nm.cancel(notifId)
            return
        }
        val md = player.mediaMetadata
        val style = MediaStyleNotificationHelper.MediaStyle(session)
            .setShowActionsInCompactView(0, 1, 2)
        val builder = NotificationCompat.Builder(this, DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(md.title ?: "Serenade")
            .setContentText(md.artist ?: "")
            .setStyle(style)
            .setOngoing(player.playWhenReady)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(session.sessionActivity)
            .addAction(
                R.drawable.ic_notif_prev, "Sebelumnya",
                MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS),
            )
            .addAction(
                if (player.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play,
                if (player.isPlaying) "Jeda" else "Putar",
                MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_PLAY_PAUSE),
            )
            .addAction(
                R.drawable.ic_notif_next, "Berikutnya",
                MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_SKIP_TO_NEXT),
            )

        fun post(b: NotificationCompat.Builder) {
            val n = b.build()
            runCatching { nm.notify(notifId, n) }
            if (startInForegroundRequired) {
                runCatching {
                    ServiceCompat.startForeground(
                        this, notifId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                    )
                }
            }
        }

        val uri = md.artworkUri
        if (uri != null) {
            Coil.imageLoader(this).enqueue(
                ImageRequest.Builder(this)
                    .data(uri)
                    .allowHardware(false)
                    .target(
                        onSuccess = { post(builder.setLargeIcon(it.toBitmap())) },
                        onError = { post(builder) },
                    )
                    .build(),
            )
        } else {
            post(builder)
        }
    }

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