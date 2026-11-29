package com.serenade.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import com.serenade.app.MainActivity
import com.serenade.app.R
import com.serenade.app.SerenadeApp
import com.serenade.app.data.Song

/**
 * Mesin state widget: membangun RemoteViews untuk tiap varian dari state
 * playback engine. Dipanggil saat event player, aksi widget, dan tick
 * progress (1 detik saat memutar, hanya bila ada widget terpasang).
 */
object WidgetUpdater {

    // Flag per varian = view id mana yang benar-benar ada di layout. Wajib:
    // RemoteViews melempar saat di-set ke id yang tidak ada (mis. w_cast di
    // widget_small, w_art/w_prev di widget_compact) → "Problem loading widget".
    private data class Variant(
        val provider: Class<out AppWidgetProvider>,
        val layout: Int,
        val compact: Boolean,
        val hasProgress: Boolean,
        val hasFullControls: Boolean,
        val hasArt: Boolean,
        val hasEq: Boolean,
        val hasCast: Boolean,
        val hasPrev: Boolean,
    )

    private val variants = listOf(
        Variant(SmallWidgetProvider::class.java, R.layout.widget_small, compact = false, hasProgress = false, hasFullControls = false, hasArt = true, hasEq = true, hasCast = false, hasPrev = true),
        Variant(MediumWidgetProvider::class.java, R.layout.widget_medium, compact = false, hasProgress = true, hasFullControls = true, hasArt = true, hasEq = true, hasCast = true, hasPrev = true),
        Variant(WideWidgetProvider::class.java, R.layout.widget_wide, compact = false, hasProgress = true, hasFullControls = true, hasArt = true, hasEq = true, hasCast = true, hasPrev = true),
        Variant(CompactWidgetProvider::class.java, R.layout.widget_compact, compact = true, hasProgress = false, hasFullControls = false, hasArt = false, hasEq = false, hasCast = false, hasPrev = false),
        Variant(NowPlayingWidgetProvider::class.java, R.layout.widget_nowplaying, compact = false, hasProgress = true, hasFullControls = false, hasArt = true, hasEq = true, hasCast = true, hasPrev = true),
    )

    private var artKey: String? = null
    private var artBitmap: Bitmap? = null
    private var loadingKey: String? = null
    private val lastSongIds = HashMap<Class<*>, String?>()

    private val EQ_FRAMES = intArrayOf(
        R.drawable.ic_w_eq_f1, R.drawable.ic_w_eq_f2, R.drawable.ic_w_eq_f3, R.drawable.ic_w_eq_f4,
    )

    fun hasWidgets(context: Context): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        return variants.any {
            mgr.getAppWidgetIds(ComponentName(context, it.provider)).isNotEmpty()
        }
    }

    fun updateAll(context: Context) {
        val app = context.applicationContext as? SerenadeApp ?: return
        val engine = app.engine
        val mgr = AppWidgetManager.getInstance(context)

        val song = engine.currentSong
        val playing = engine.isPlaying.value
        val posMs = engine.positionMs.value
        val durMs = engine.durationMs.value
        val shuffle = engine.shuffle.value
        val repeat = engine.repeat.value

        // Artwork: cache per URL, load async lalu refresh.
        val thumb = song?.thumbnail.orEmpty()
        if (song == null) {
            artKey = null
            artBitmap = null
        } else if (thumb.isNotBlank() && thumb != artKey && thumb != loadingKey) {
            loadingKey = thumb
            Coil.imageLoader(context).enqueue(
                ImageRequest.Builder(context)
                    .data(thumb)
                    .allowHardware(false)
                    .size(256)
                    .target(
                        onSuccess = { d ->
                            artKey = thumb
                            artBitmap = roundCorners(d.toBitmap(), 28f)
                            loadingKey = null
                            updateAll(context)
                        },
                        onError = { loadingKey = null },
                    )
                    .build(),
            )
        }

        for (v in variants) {
            val ids = mgr.getAppWidgetIds(ComponentName(context, v.provider))
            if (ids.isEmpty()) continue
            val rv = build(context, v, song, playing, posMs, durMs, shuffle, repeat)
            mgr.updateAppWidget(ids, rv)
        }
    }

    private fun build(
        context: Context,
        v: Variant,
        song: Song?,
        playing: Boolean,
        posMs: Long,
        durMs: Long,
        shuffle: Boolean,
        repeat: Int,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, v.layout)

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        rv.setOnClickPendingIntent(R.id.w_root, openApp)

        if (song == null) {
            rv.setTextViewText(R.id.w_title, "Serenade")
            rv.setTextViewText(R.id.w_artist, "Belum ada yang diputar")
            if (v.hasArt) rv.setViewVisibility(R.id.w_art, View.GONE)
        } else {
            rv.setTextViewText(R.id.w_title, song.title)
            rv.setTextViewText(R.id.w_artist, song.artist)
            if (v.hasArt) {
                rv.setViewVisibility(R.id.w_art, View.VISIBLE)
                if (artBitmap != null && artKey == song.thumbnail) {
                    rv.setImageViewBitmap(R.id.w_art, artBitmap)
                } else {
                    rv.setImageViewResource(R.id.w_art, R.drawable.ic_notification)
                }
            }
        }

        if (v.hasProgress) {
            val max = (durMs / 1000).toInt().coerceAtLeast(1)
            val p = (posMs / 1000).toInt().coerceIn(0, max)
            rv.setProgressBar(R.id.w_progress, max, p, false)
            rv.setTextViewText(R.id.w_time_now, fmt(p))
            rv.setTextViewText(R.id.w_time_total, fmt(max))
        }

        // Kontrol dasar (semua varian).
        if (v.hasPrev) {
            rv.setOnClickPendingIntent(R.id.w_prev, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_PREV, 11))
        }
        rv.setOnClickPendingIntent(R.id.w_play, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_PLAY_PAUSE, 10))
        rv.setOnClickPendingIntent(R.id.w_next, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_NEXT, 12))
        if (v.compact) {
            rv.setImageViewResource(
                R.id.w_play,
                if (playing) R.drawable.ic_notif_pause else R.drawable.ic_notif_play,
            )
        } else {
            rv.setImageViewResource(
                R.id.w_play_icon,
                if (playing) R.drawable.ic_w_pause_black else R.drawable.ic_w_play_black,
            )
        }

        // Denyut halus tombol putar saat memutar (RemoteViews tick-driven).
        val tNow = System.currentTimeMillis()
        val pulse = if (playing) 0.82f + 0.18f * (0.5f + 0.5f * kotlin.math.sin(tNow / 380.0).toFloat()) else 1f
        rv.setFloat(R.id.w_play, "setAlpha", pulse)

        val accent = getAccentColor(context)

        // Kontrol lengkap (medium/wide): shuffle, repeat, cast.
        if (v.hasFullControls) {
            rv.setOnClickPendingIntent(R.id.w_shuffle, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_SHUFFLE, 13))
            rv.setOnClickPendingIntent(R.id.w_repeat, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_REPEAT, 14))
            rv.setOnClickPendingIntent(R.id.w_cast, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_OUTPUT, 15))
            rv.setInt(R.id.w_shuffle, "setColorFilter", if (shuffle) accent else GRAY)
            rv.setImageViewResource(R.id.w_repeat, if (repeat == 2) R.drawable.ic_w_repeat_one else R.drawable.ic_w_repeat)
            rv.setInt(R.id.w_repeat, "setColorFilter", if (repeat > 0) accent else GRAY)
        } else if (v.hasCast) {
            // small & nowplaying: cast saja bila ada di layout.
            rv.setOnClickPendingIntent(R.id.w_cast, WidgetActionReceiver.pendingIntent(context, WidgetActionReceiver.ACTION_OUTPUT, 15))
        }

        // Equalizer naik-turun: frame berganti tiap tick saat memutar.
        if (v.hasEq) {
            val frame = if (playing) EQ_FRAMES[((System.currentTimeMillis() / 450) % 4).toInt()] else R.drawable.ic_w_eq_f1
            rv.setImageViewResource(R.id.w_eq, frame)
            rv.setInt(R.id.w_eq, "setColorFilter", if (playing) accent else GRAY)
        }

        // Ganti lagu: fade lembut masuk (alpha dipulihkan pada tick berikutnya).
        val songId = song?.videoId
        val prevId = lastSongIds[v.provider]
        lastSongIds[v.provider] = songId
        val fade = if (songId != prevId && songId != null) 0.25f else 1f
        if (v.hasArt) rv.setFloat(R.id.w_art, "setAlpha", fade)
        rv.setFloat(R.id.w_title, "setAlpha", fade)
        rv.setFloat(R.id.w_artist, "setAlpha", fade)

        return rv
    }

    private fun fmt(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

    private fun roundCorners(src: Bitmap, radius: Float): Bitmap {
        val size = 256
        val scaled = Bitmap.createScaledBitmap(src, size, size, true)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        return out
    }

    private fun getAccentColor(context: Context): Int {
        val prefs = context.getSharedPreferences("serenade_settings", Context.MODE_PRIVATE)
        val accentStr = prefs.getString("accent", "Dynamic")
        if (accentStr == "Custom" && prefs.contains("custom_color")) {
            return prefs.getLong("custom_color", 0xFF3482FFL).toInt()
        }
        return when (accentStr) {
            "MiuBlue" -> 0xFF3482FF.toInt()
            "Blue" -> 0xFF415F91.toInt()
            "Violet" -> 0xFF6750A4.toInt()
            "Green" -> 0xFF356A35.toInt()
            "Orange" -> 0xFF8B4F23.toInt()
            else -> 0xFF3482FF.toInt()
        }
    }

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GRAY = 0xFF6E6E73.toInt()
}