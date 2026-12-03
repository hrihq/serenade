package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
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
        val artists = Stats.topArtists(filtered, 5)
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val style = ShareCardStyle(accent)
        val numbers = NumberFormat.getIntegerInstance(Locale("id"))
        val year = Stats.currentYear()

        val peach = 0xFFF5A9A0.toInt()
        val peachDim = 0xFFE2908A.toInt()
        val white = 0xFFFFFFFF.toInt()
        val muted = ColorUtils.setAlphaComponent(white, 150)

        // Latar gelap + aurora.
        canvas.drawRect(0f, 0f, 1080f, 1920f, Paint().apply { color = 0xFF0B0B0F.toInt() })
        fun blob(cx: Float, cy: Float, r: Float, color: Int, alpha: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, r,
                    ColorUtils.setAlphaComponent(color, (alpha * 255).toInt()),
                    0x00000000,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, r, paint)
        }
        blob(120f, 40f, 620f, 0xFF3BE08C.toInt(), 0.55f)
        blob(980f, 20f, 540f, 0xFF3AA0FF.toInt(), 0.5f)
        blob(20f, 520f, 470f, 0xFFFF5F5F.toInt(), 0.4f)
        blob(1060f, 760f, 520f, 0xFF9B5BFF.toInt(), 0.3f)
        blob(540f, 1990f, 720f, 0xFFFFD84D.toInt(), 0.14f)

        // Kepala.
        canvas.drawText("SERENADE / WRAPPED $year", 72f, 132f, style.text(34f, peach, bold = true))
        canvas.drawText(periodLabel(period), 72f, 192f, style.text(30f, muted))

        // Sampul juara satu.
        val hero = style.artwork(context, top.firstOrNull()?.first?.thumbnail.orEmpty(), 480)
        style.cover(canvas, hero, RectF(300f, 250f, 780f, 730f), 8f)

        // Dua kolom: artis & lagu.
        val headerPaint = style.text(26f, peachDim, bold = true)
        canvas.drawText("ARTIS TERATAS", 72f, 812f, headerPaint)
        canvas.drawText("LAGU TERATAS", 560f, 812f, headerPaint)
        val rankPaint = style.text(30f, peach, bold = true)
        val namePaint = style.text(30f, white, bold = true)
        artists.forEachIndexed { index, (name, _) ->
            val baseline = 878f + index * 58f
            canvas.drawText("${index + 1}", 72f, baseline, rankPaint)
            style.line(canvas, name, 110f, baseline, 400f, namePaint)
        }
        top.forEachIndexed { index, (song, _) ->
            val baseline = 878f + index * 76f
            canvas.drawText("${index + 1}", 560f, baseline, rankPaint)
            style.line(canvas, song.title, 598f, baseline, 410f, namePaint)
            style.line(canvas, song.artist, 598f, baseline + 30f, 410f, style.text(22f, peachDim))
        }

        // Statistik besar.
        val labelPaint = style.text(24f, peachDim)
        canvas.drawText("MENIT MENDENGARKAN", 72f, 1252f, labelPaint)
        canvas.drawText("TOTAL PUTAR", 560f, 1252f, labelPaint)
        canvas.drawText(numbers.format(minutes), 72f, 1348f, style.text(76f, peach, bold = true))
        canvas.drawText(numbers.format(Stats.totalPlays(filtered)), 560f, 1348f, style.text(76f, peach, bold = true))

        // Kaki.
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(white, 40)
            strokeWidth = 2f
        }
        canvas.drawLine(72f, 1470f, 1008f, 1470f, divider)
        canvas.drawText("Setiap nada punya cerita.", 72f, 1580f, style.text(40f, white, bold = true))
        canvas.drawText("Bagaimana ceritamu?", 72f, 1640f, style.text(28f, muted))
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = peach }
        canvas.drawCircle(94f, 1812f, 24f, dot)
        canvas.drawText("SERENADE / WRAPPED $year", 136f, 1824f, style.text(26f, peach, bold = true))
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
