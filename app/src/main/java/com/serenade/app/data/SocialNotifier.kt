package com.serenade.app.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object SocialNotifier {
    private const val CHANNEL = "social_follows"
    private const val BASE_ID = 5800

    fun notifyNewFollower(context: Context, followerName: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Pengikut Baru", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Pemberitahuan saat ada pengguna yang mengikuti profil Anda"
                },
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val open = PendingIntent.getActivity(
            context,
            20,
            Intent(context, com.serenade.app.MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val name = followerName.trim().ifBlank { "Seseorang" }
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(com.serenade.app.R.drawable.ic_launcher_monochrome)
            .setContentTitle("Pengikut Baru di Serenade")
            .setContentText("$name mulai mengikuti Anda.")
            .setStyle(Notification.BigTextStyle().bigText("$name mulai mengikuti profil musik Anda di Serenade."))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()

        runCatching {
            val notifId = BASE_ID + (name.hashCode() and 0x7FFF)
            nm.notify(notifId, n)
        }
    }

    private const val CHANNEL_INVITE = "social_invites"
    private const val BASE_INVITE_ID = 5900

    fun notifyInviteTogether(context: Context, hostName: String, roomCode: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_INVITE) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_INVITE, "Undangan Listen Together", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Pemberitahuan saat diajak mendengarkan musik bersama teman"
                },
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openIntent = Intent(context, com.serenade.app.MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse("https://serenade.app/together?room=$roomCode")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val open = PendingIntent.getActivity(
            context,
            21,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val host = hostName.trim().ifBlank { "Teman Anda" }
        val n = Notification.Builder(context, CHANNEL_INVITE)
            .setSmallIcon(com.serenade.app.R.drawable.ic_launcher_monochrome)
            .setContentTitle("Ajakan Listen Together")
            .setContentText("$host mengajak kamu mendengarkan lagu bersama di room $roomCode!")
            .setStyle(Notification.BigTextStyle().bigText("$host mengajak kamu mendengarkan lagu bersama di room $roomCode! Ketuk untuk langsung bergabung."))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()

        runCatching {
            val notifId = BASE_INVITE_ID + (roomCode.hashCode() and 0x7FFF)
            nm.notify(notifId, n)
        }
    }
}
