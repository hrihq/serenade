package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.RecapPeriod
import com.serenade.app.data.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

object RecapShareImage {
    fun periodLabel(period: RecapPeriod): String = when (period) {
        RecapPeriod.MONTH -> SimpleDateFormat("MMMM yyyy", Locale("id")).format(System.currentTimeMillis())
        RecapPeriod.YEAR -> "Tahun ${Stats.currentYear()}"
        RecapPeriod.ALL -> "Sepanjang waktu"
    }

    suspend fun render(
        context: Context,
        events: List<PlayEvent>,
        period: RecapPeriod,
        accent: Int,
        listenTotalMs: Long = 0L,
        listenMonths: Map<String, Long> = emptyMap(),
    ): Bitmap = withContext(Dispatchers.IO) {
        val filtered = Stats.filter(events, period)
        val minutes = Stats.realMinutes(listenTotalMs, listenMonths, period)
        val top = Stats.topSongs(filtered, 5)
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val style = ShareCardStyle(accent)
        val numbers = NumberFormat.getIntegerInstance(Locale("id"))
        style.background(canvas)
        canvas.drawText("SERENADE / RECAP", 72f, 144f, style.text(28f, style.highlight, bold = true))
        val periodPaint = style.text(30f, style.muted)
        style.line(canvas, periodLabel(period), 72f, 206f, 936f, periodPaint)
        canvas.drawText("Musikmu,", 66f, 354f, style.text(108f, bold = true))
        canvas.drawText("ceritamu.", 66f, 470f, style.text(108f, style.highlight, bold = true))
        val values = listOf(
            numbers.format(Stats.totalPlays(filtered)) to "Kali diputar",
            numbers.format(minutes) to "Menit didengar",
            numbers.format(Stats.uniqueArtists(filtered)) to "Artis didengar",
        )
        values.forEachIndexed { index, (value, label) ->
            val left = 72f + index * 320f
            style.panel(canvas, RectF(left, 542f, left + 296f, 766f), 32f)
            style.line(canvas, value, left + 24f, 650f, 248f, style.text(64f, bold = true))
            canvas.drawText(label, left + 24f, 716f, style.text(25f, style.muted))
        }
        canvas.drawText("LAGU YANG MENEMANIMU", 72f, 860f, style.text(28f, style.highlight, bold = true))
        if (top.isEmpty()) {
            style.panel(canvas, RectF(72f, 920f, 1008f, 1250f))
            canvas.drawText("Ceritamu baru dimulai.", 112f, 1040f, style.text(44f, bold = true))
            canvas.drawText("Putar lagu favorit dan buat kenangan baru.", 112f, 1120f, style.text(30f, style.muted))
        }
        top.forEachIndexed { index, (song, count) ->
            val rowTop = 912f + index * 148f
            style.panel(canvas, RectF(72f, rowTop, 1008f, rowTop + 132f), 28f)
            canvas.drawText((index + 1).toString().padStart(2, '0'), 96f, rowTop + 80f, style.text(30f, style.highlight, bold = true))
            val artwork = style.artwork(context, song.thumbnail, 160)
            style.cover(canvas, artwork, RectF(162f, rowTop + 16f, 262f, rowTop + 116f), 20f)
            style.line(canvas, song.title, 288f, rowTop + 54f, 532f, style.text(34f, bold = true))
            style.line(canvas, song.artist, 288f, rowTop + 98f, 532f, style.text(27f, style.muted))
            val countPaint = style.text(26f, style.highlight)
            val countText = "${numbers.format(count)}×"
            style.line(canvas, countText, 850f, rowTop + 78f, 132f, countPaint)
        }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(style.highlight, 38); strokeWidth = 2f }
        canvas.drawLine(72f, 1720f, 1008f, 1720f, divider)
        canvas.drawText("Setiap nada punya cerita.", 72f, 1794f, style.text(38f, bold = true))
        canvas.drawText("Ini cerita musikku. Bagaimana denganmu?", 72f, 1850f, style.text(28f, style.muted))
        bitmap
    }

    fun share(context: Context, bmp: Bitmap, targetPackage: String?, caption: String = "Recap musik saya dari Serenade") {
        val dir = java.io.File(context.cacheDir, "recap")
        dir.mkdirs()
        val file = java.io.File(dir, "share.png")
        java.io.FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file,
        )
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_TEXT, caption)
            clipData = android.content.ClipData.newRawUri("Bagikan", uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val target = targetPackage?.takeIf {
            runCatching { context.packageManager.getLaunchIntentForPackage(it) != null }.getOrDefault(false)
        }
        val intent = if (target != null) {
            send.setPackage(target)
        } else {
            android.content.Intent.createChooser(send, "Bagikan")
        }
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
