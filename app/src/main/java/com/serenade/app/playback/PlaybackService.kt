package com.serenade.app.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media.session.MediaButtonReceiver
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import coil.Coil
import coil.request.ImageRequest
import com.serenade.app.MainActivity
import com.serenade.app.R
import com.serenade.app.SerenadeApp

/**
 * Service media playback + notifikasi media.
 *
 * Notifikasi dikelola SATU jalur (ID & channel tunggal → tidak dobel):
 * listener player sendiri + hook onUpdateNotification media3 sama-sama
 * memanggil [refreshNotification]. Tidak ada placeholder "Menyiapkan musik":
 * begitu ada media item, judul/artis/artwork langsung tampil; saat idle tanpa
 * media, notifikasi dibersihkan dan service berhenti — tidak ada yang nyangkut.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var engine: PlaybackEngine
    private val notifId = DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID
    private val channelId = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID

    private var artKey: String? = null
    private var artBitmap: Bitmap? = null

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) = refreshNotification()
        override fun onIsPlayingChanged(isPlaying: Boolean) = refreshNotification()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            artKey = null
            refreshNotification()
        }
        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = refreshNotification()
    }

    override fun onCreate() {
        super.onCreate()
        engine = (application as SerenadeApp).engine

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Pemutaran media", NotificationManager.IMPORTANCE_LOW),
        )

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // SystemUI (QS / lockscreen / media resumption) hanya menampilkan tombol
        // prev/next bila player meng-advertise COMMAND_SEEK_TO_NEXT/PREVIOUS.
        // ExoPlayer di sini selalu berisi SATU item (antrian dikelola sendiri oleh
        // PlaybackEngine lewat setMediaItem), jadi COMMAND_SEEK_TO_NEXT absen →
        // tombol "lanjut" hilang. Bungkus dengan ForwardingPlayer: advertise
        // command-nya + routing langsung ke antrian engine.
        val sessionPlayer = object : ForwardingPlayer(engine.player) {
            private val seeks = intArrayOf(
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            )

            override fun isCommandAvailable(command: Int): Boolean =
                command in seeks || super.isCommandAvailable(command)

            override fun getAvailableCommands(): Player.Commands =
                super.getAvailableCommands().buildUpon().addAll(*seeks).build()

            override fun seekToNext() { engine.next() }
            override fun seekToNextMediaItem() { engine.next() }
            override fun seekToPrevious() { engine.previous() }
            override fun seekToPreviousMediaItem() { engine.previous() }
        }
        session = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(pending)
            .setBitmapLoader(CoilBitmapLoader(this))
            .build()

        engine.player.addListener(playerListener)
        refreshNotification()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        refreshNotification()
    }

    private fun refreshNotification() {
        val s = session ?: return
        val player = s.player
        val nm = NotificationManagerCompat.from(this)

        // Idle tanpa media: bersihkan total, jangan tinggalkan notifikasi nyangkut.
        if (player.mediaItemCount == 0) {
            nm.cancel(notifId)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val md = player.mediaMetadata
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(md.title ?: "Serenade")
            .setContentText(md.artist ?: "")
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(s).setShowActionsInCompactView(0, 1, 2),
            )
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setShowWhen(false)
            .setOngoing(player.playWhenReady)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(s.sessionActivity)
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

        val key = md.artworkUri?.toString()
        when {
            key != null && key == artKey && artBitmap != null ->
                post(builder.setLargeIcon(artBitmap))
            key != null -> {
                post(builder)
                Coil.imageLoader(this).enqueue(
                    ImageRequest.Builder(this)
                        .data(key)
                        .allowHardware(false)
                        .size(256)
                        .target(
                            onSuccess = { d ->
                                artKey = key
                                artBitmap = d.toBitmap()
                                post(builder.setLargeIcon(artBitmap))
                            },
                        )
                        .build(),
                )
            }
            else -> post(builder)
        }
    }

    private fun post(b: NotificationCompat.Builder) {
        val n = b.build()
        runCatching { NotificationManagerCompat.from(this).notify(notifId, n) }
        val player = session?.player ?: return
        if (player.playWhenReady || player.isPlaying) {
            runCatching {
                ServiceCompat.startForeground(
                    this, notifId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // App di-swipe dari recent apps → musik HARUS berhenti.
        // (Keluar app lewat home tidak memicu ini; playback latar tetap jalan.)
        if (::engine.isInitialized) engine.stop()
        stopSelf()
    }

    override fun onDestroy() {
        if (::engine.isInitialized) engine.player.removeListener(playerListener)
        NotificationManagerCompat.from(this).cancel(notifId)
        session?.release()
        session = null
        super.onDestroy()
    }
}