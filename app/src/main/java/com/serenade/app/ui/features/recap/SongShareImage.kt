package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import com.serenade.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Kartu "sedang diputar" 1080×1920 untuk dibagikan ke IG/WA:
 * latar artwork blur, sampul besar, judul/artis, pill aksen.
 */
object SongShareImage {

    suspend fun render(context: Context, song: Song, accent: Int): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val white = Color.WHITE
        val gray = Color.parseColor("#9A9A9E")

        c.drawColor(Color.parseColor("#080808"))

        val art = runCatching {
            Coil.imageLoader(context).execute(
                ImageRequest.Builder(context)
                    .data(song.thumbnail)
                    .allowHardware(false)
                    .size(512)
                    .build(),
            ).drawable?.toBitmap()
        }.getOrNull()

        // Latar: artwork di-blur kasar (downscale → upscale) + overlay gelap.
        if (art != null) {
            val small = Bitmap.createScaledBitmap(art, 48, 85, true)
            val blurred = Bitmap.createScaledBitmap(small, w, h, true)
            c.drawBitmap(blurred, 0f, 0f, null)
        }
        c.drawColor(Color.argb(205, 8, 8, 10))

        // Alur vinyl samar.
        val groove = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141414")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        for (r in 340..780 step 46) c.drawCircle(-140f, 2060f, r.toFloat(), groove)

        fun paint(size: Float, color: Int, bold: Boolean = false, spacing: Float = 0f): Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = Typeface.create(
                    if (bold) "sans-serif-black" else "sans-serif-medium",
                    Typeface.NORMAL,
                )
                letterSpacing = spacing
            }

        // Header: tanpa branding — hanya label "NOW PLAYING".
        val np = paint(28f, gray, spacing = 0.22f)
        val npText = "NOW PLAYING"
        c.drawText(npText, 1008f - np.measureText(npText), 126f, np)

        // Sampul besar.
        if (art != null) {
            c.drawBitmap(rounded(art, 620, 44f), 230f, 380f, null)
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#22FFFFFF")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            c.drawRoundRect(RectF(230f, 380f, 850f, 1000f), 44f, 44f, border)
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A2C") }
            c.drawRoundRect(RectF(230f, 380f, 850f, 1000f), 44f, 44f, ph)
        }

        // Judul + artis: judul maksimal 2 baris biar judul panjang terbaca.
        val titlePaint = paint(58f, white, bold = true)
        val titleText = TextUtils.ellipsize(song.title, TextPaint(titlePaint), 940f, TextUtils.TruncateAt.END).toString()
        val titleLines = wrapTitle(titleText, titlePaint, 940f)
        val lineH = 68f
        var titleY = if (titleLines.size > 1) 1120f else 1150f
        titleLines.forEach { line ->
            c.drawText(line, (w - titlePaint.measureText(line)) / 2f, titleY, titlePaint)
            titleY += lineH
        }
        val artistPaint = paint(40f, gray)
        val artist = TextUtils.ellipsize(song.artist, TextPaint(artistPaint), 940f, TextUtils.TruncateAt.END).toString()
        c.drawText(artist, (w - artistPaint.measureText(artist)) / 2f, titleY + 22f, artistPaint)

        // Pill aksen.
        val pillText = "Sedang diputar"
        val pillPaint = paint(30f, accent)
        val pw = pillPaint.measureText(pillText) + 88f
        val accentSoft = (accent and 0x00FFFFFF) or 0x2E000000
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentSoft }
        c.drawRoundRect(RectF((w - pw) / 2f, 1290f, (w + pw) / 2f, 1366f), 38f, 38f, pillBg)
        c.drawText(pillText, (w - pillPaint.measureText(pillText)) / 2f, 1340f, pillPaint)

        bmp
    }

    private fun wrapTitle(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val out = ArrayList<String>(2)
        var line = ""
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) line = candidate
            else if (line.isNotEmpty()) { out.add(line); line = word } else { line = word }
        }
        if (line.isNotEmpty()) out.add(line)
        return if (out.size <= 2) out else listOf(out.first(), out.drop(1).joinToString(" ") + "\u2026")
    }

    private fun rounded(src: Bitmap, size: Int, radius: Float): Bitmap {
        val scaled = Bitmap.createScaledBitmap(src, size, size, true)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        return out
    }
}