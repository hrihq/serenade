package com.serenade.app.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.serenade.app.SerenadeApp

/**
 * Aksi kontrol widget → langsung ke playback engine (proses yang sama
 * dengan service pemutaran, jadi tetap jalan saat app di background).
 */
class WidgetActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PLAY_PAUSE = "com.serenade.app.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.serenade.app.widget.NEXT"
        const val ACTION_PREV = "com.serenade.app.widget.PREV"
        const val ACTION_SHUFFLE = "com.serenade.app.widget.SHUFFLE"
        const val ACTION_REPEAT = "com.serenade.app.widget.REPEAT"
        const val ACTION_OUTPUT = "com.serenade.app.widget.OUTPUT"

        fun pendingIntent(context: Context, action: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, WidgetActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? SerenadeApp ?: return
        val engine = app.engine
        when (intent.action) {
            ACTION_PLAY_PAUSE -> engine.togglePlay()
            ACTION_NEXT -> engine.next()
            ACTION_PREV -> engine.previous()
            ACTION_SHUFFLE -> engine.toggleShuffle()
            ACTION_REPEAT -> engine.cycleRepeat()
            ACTION_OUTPUT -> runCatching {
                context.startActivity(
                    Intent("android.settings.MEDIA_OUTPUT_SETTINGS")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        WidgetUpdater.updateAll(context)
    }
}