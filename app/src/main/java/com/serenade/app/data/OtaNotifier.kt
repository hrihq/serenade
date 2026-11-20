package com.serenade.app.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Notifikasi pembaruan: Cek otomatis sekali per hari; bila ada versi baru,
 * pengguna diberi tahu dan bisa langsung mengunduh dari notifikasi.
 * Memasang tetap lewat notifikasi sistem DownloadManager -> pemasang paket.
 */
object OtaNotifier {

    private const val CHANNEL = "pembaruan"
    private const val NOTIF_ID = 4701
    const val ACTION_DOWNLOAD = "com.serenade.app.OTA_DOWNLOAD"
    const val EXTRA_URL = "apkUrl"

    fun notifyUpdate(context: Context, status: OtaChecker.Status.UpdateAvailable) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Pembaruan aplikasi", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Versi baru Serenade tersedia"
                },
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val open = PendingIntent.getActivity(
            context, 10,
            Intent(context, com.serenade.app.MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val download = PendingIntent.getBroadcast(
            context, 11,
            Intent(context, OtaInstallReceiver::class.java).setAction(ACTION_DOWNLOAD).putExtra(EXTRA_URL, status.apkUrl),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val lines = status.changelog.trim().lines().filter { it.isNotBlank() }
        val headline = lines.firstOrNull()?.take(120)
            ?: "Versi baru tersedia — ketuk Unduh untuk memasang."

        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(com.serenade.app.R.drawable.ic_launcher_monochrome)
            .setContentTitle("Pembaruan Serenade ${status.latest}")
            .setContentText(headline)
            .setStyle(Notification.BigTextStyle().bigText(lines.take(6).joinToString("\n").ifBlank { headline }))
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Unduh", download)   // ikon 0 = tanpa ikon, aman di semua API
            .build()

        runCatching { nm.notify(NOTIF_ID, n) }
    }

    fun clear(context: Context) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIF_ID)
        }
    }
}
