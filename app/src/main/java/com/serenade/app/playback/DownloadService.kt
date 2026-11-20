package com.serenade.app.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.serenade.app.SerenadeApp
import com.serenade.app.data.OfflineStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service unduhan lagu offline: proses tetap hidup saat
 * aplikasi ditutup / layar mati. Notifikasi menampilkan progres agregat
 * (x/y lagu • persen) + tombol Batal. Batch dikerjakan OfflineStore.runBatch.
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val offline = (application as SerenadeApp).offline
        if (intent?.action == ACTION_CANCEL) {
            offline.cancel()
            return START_NOT_STICKY
        }
        ensureChannel()
        startForeground(NOTIF_ID, buildNotification(offline.progress.value))
        if (job?.isActive != true) {
            job = scope.launch {
                val watcher = launch {
                    offline.progress.collect { p ->
                        if (p != null) {
                            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                            nm.notify(NOTIF_ID, buildNotification(p))
                        }
                    }
                }
                try {
                    offline.runBatch()
                } finally {
                    watcher.cancel()
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Unduhan lagu", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    private fun buildNotification(p: OfflineStore.Batch?): Notification {
        val cancelIntent = PendingIntent.getService(
            this, 1,
            Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (p == null) "Menyiapkan…" else "${p.done}/${p.total} lagu • ${p.percent}%"
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Mengunduh lagu offline")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Batal", cancelIntent)
        if (p != null) {
            builder.setProgress(100, p.percent, false)
            if (p.current.isNotBlank()) builder.setSubText(p.current)
        } else {
            builder.setProgress(100, 0, true)
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL = "serenade_downloads"
        private const val NOTIF_ID = 42
        const val ACTION_CANCEL = "com.serenade.app.CANCEL_DOWNLOAD"
    }
}
