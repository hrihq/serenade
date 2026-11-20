package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
 * Kartu estetik gaya "floating music player di atas foto":
 * pengguna pilih lagu + foto latar + template → gambar 1080×1920.
 *
 * Template: 0 Klasik, 1 Float, 2 Kaca, 3 Polaroid, 4 Tipografi, 5 Vinyl.
 * Tanpa foto: latar artwork blur. Semua elemen digambar Canvas
 * (ikon play/heart/progress sebagai path, bukan font).
 */
object AestheticCard {

    const val TEMPLATE_NAMES = "Klasik,Float,Kaca,Polaroid,Tipografi,Vinyl"

    suspend fun render(
        context: Context,
        song: Song,
        photoPath: String?,
        template: Int,
        accent: Int,
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val white = Color.WHITE
        val gray = Color.parseColor("#A8A8AE")

        val art = runCatching {
            Coil.imageLoader(context).execute(
                ImageRequest.Builder(context)
                    .data(song.thumbnail)
                    .allowHardware(false)
                    .size(640)
                    .build(),
            ).drawable?.toBitmap()
        }.getOrNull()

        val photo = photoPath?.let {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(it, opts)
                var sample = 1
                while (opts.outWidth / sample > 1400 || opts.outHeight / sample > 2400) sample *= 2
                BitmapFactory.decodeFile(it, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }

        fun paint(size: Float, color: Int, bold: Boolean = false, italic: Boolean = false, spacing: Float = 0f): Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = Typeface.create(
                    "sans-serif" + (if (bold) "-black" else if (italic) "-medium" else "-medium"),
                    if (italic) Typeface.ITALIC else Typeface.NORMAL,
                )
                letterSpacing = spacing
            }

        fun ellip(text: String, p: Paint, maxW: Float): String =
            TextUtils.ellipsize(text, TextPaint(p), maxW, TextUtils.TruncateAt.END).toString()

        // ── Latar ──
        c.drawColor(Color.parseColor("#08080A"))
        when {
            photo != null -> {
                c.drawBitmap(coverCrop(photo, w, h), 0f, 0f, null)
            }
            art != null -> {
                val small = Bitmap.createScaledBitmap(art, 48, 85, true)
                c.drawBitmap(Bitmap.createScaledBitmap(small, w, h, true), 0f, 0f, null)
            }
        }

        // ── Ikon path ──
        fun heart(cx: Float, cy: Float, r: Float, color: Int) {
            val p = Path()
            p.moveTo(cx, cy + 0.9f * r)
            p.cubicTo(cx - 1.4f * r, cy - 0.1f * r, cx - 0.7f * r, cy - 1.1f * r, cx, cy - 0.35f * r)
            p.cubicTo(cx + 0.7f * r, cy - 1.1f * r, cx + 1.4f * r, cy - 0.1f * r, cx, cy + 0.9f * r)
            c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }

        fun play(cx: Float, cy: Float, r: Float, color: Int) {
            val p = Path()
            p.moveTo(cx - r * 0.5f, cy - r)
            p.lineTo(cx + r, cy)
            p.lineTo(cx - r * 0.5f, cy + r)
            p.close()
            c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }

        fun skip(cx: Float, cy: Float, r: Float, color: Int, forward: Boolean) {
            val dir = if (forward) 1f else -1f
            val p = Path()
            p.moveTo(cx - dir * r * 0.6f, cy - r * 0.7f)
            p.lineTo(cx + dir * r * 0.5f, cy)
            p.lineTo(cx - dir * r * 0.6f, cy + r * 0.7f)
            p.close()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            c.drawPath(p, paint)
            c.drawRect(cx + dir * r * 0.6f - 3f, cy - r * 0.7f, cx + dir * r * 0.6f + 3f, cy + r * 0.7f, paint)
        }

        fun progress(x: Float, y: Float, w2: Float, frac: Float, track: Int) {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = track }
            c.drawRoundRect(RectF(x, y, x + w2, y + 8f), 4f, 4f, tp)
            val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            val fw = (w2 * frac).coerceAtLeast(12f)
            c.drawRoundRect(RectF(x, y, x + fw, y + 8f), 4f, 4f, fp)
            c.drawCircle(x + fw, y + 4f, 11f, fp)
        }

        val dur = if (song.durationSec > 0) song.durationSec else 225
        val pos = (dur * 0.38f).toInt()
        fun fmt(s: Int) = "%d:%02d".format(s / 60, s % 60)
        val timeText = "${fmt(pos)} / ${fmt(dur)}"

        fun cardBg(x: Float, y: Float, w2: Float, h2: Float, radius: Float, dark: Boolean) {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (dark) Color.argb(230, 16, 16, 22) else Color.argb(60, 255, 255, 255)
            }
            c.drawRoundRect(RectF(x, y, x + w2, y + h2), radius, radius, bg)
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(40, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            c.drawRoundRect(RectF(x, y, x + w2, y + h2), radius, radius, border)
        }

        when (template) {
            0 -> { // ── Klasik: sampul besar + judul + pill ──
                c.drawColor(Color.argb(150, 8, 8, 10))
                if (art != null) {
                    c.drawBitmap(rounded(art, 620, 44f), 230f, 380f, null)
                } else {
                    c.drawRoundRect(RectF(230f, 380f, 850f, 1000f), 44f, 44f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A2C") })
                }
                val tp = paint(62f, white, bold = true)
                val title = ellip(song.title, tp, 940f)
                c.drawText(title, (w - tp.measureText(title)) / 2f, 1150f, tp)
                val ap = paint(40f, gray)
                val artist = ellip(song.artist, ap, 940f)
                c.drawText(artist, (w - ap.measureText(artist)) / 2f, 1226f, ap)
                val pillText = "Sedang diputar"
                val pp = paint(30f, accent)
                val pw = pp.measureText(pillText) + 88f
                c.drawRoundRect(RectF((w - pw) / 2f, 1290f, (w + pw) / 2f, 1366f), 38f, 38f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (accent and 0x00FFFFFF) or 0x2E000000 })
                c.drawText(pillText, (w - pp.measureText(pillText)) / 2f, 1340f, pp)
                progress(230f, 1450f, 620f, pos.toFloat() / dur, Color.argb(60, 255, 255, 255))
                val tm = paint(26f, gray)
                c.drawText(timeText, 230f, 1510f, tm)
            }

            1 -> { // ── Float: kartu melayang miring di atas foto ──
                c.drawColor(Color.argb(80, 0, 0, 0))
                val cx = 540f
                val cy = 640f
                c.save()
                c.rotate(-5f, cx, cy)
                val x = 110f
                val y = 500f
                // bayangan
                c.drawRoundRect(RectF(x + 14f, y + 26f, x + 860f + 14f, y + 290f + 26f), 44f, 44f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) })
                cardBg(x, y, 860f, 290f, 44f, dark = true)
                if (art != null) c.drawBitmap(rounded(art, 190, 28f), x + 40f, y + 50f, null)
                val tp = paint(46f, white, bold = true)
                c.drawText(ellip(song.title, tp, 470f), x + 262f, y + 105f, tp)
                val ap = paint(31f, gray)
                c.drawText(ellip(song.artist, ap, 470f), x + 262f, y + 158f, ap)
                heart(x + 790f, y + 92f, 26f, accent)
                skip(x + 330f, y + 218f, 17f, gray, false)
                play(x + 420f, y + 218f, 21f, white)
                skip(x + 510f, y + 218f, 17f, gray, true)
                progress(x + 262f, y + 252f, 470f, pos.toFloat() / dur, Color.argb(50, 255, 255, 255))
                val tm = paint(24f, gray)
                c.drawText(timeText, x + 742f, y + 262f, tm)
                c.restore()
                // kartu kecil kedua (lagu sama, sudut lain) untuk kedalaman
                c.save()
                c.rotate(4f, 760f, 1300f)
                c.drawRoundRect(RectF(560f, 1230f, 1000f, 1370f), 32f, 32f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 16, 16, 22) })
                if (art != null) c.drawBitmap(rounded(art, 100, 20f), 585f, 1250f, null)
                val tp2 = paint(30f, white, bold = true)
                c.drawText(ellip(song.title, tp2, 270f), 705f, 1290f, tp2)
                val ap2 = paint(23f, gray)
                c.drawText(ellip(song.artist, ap2, 270f), 705f, 1330f, ap2)
                c.restore()
            }

            2 -> { // ── Kaca: kartu glass di bawah ──
                val scrim = Paint().apply {
                    shader = LinearGradient(0f, 1100f, 0f, 1920f,
                        Color.TRANSPARENT, Color.argb(190, 0, 0, 0), Shader.TileMode.CLAMP)
                }
                c.drawRect(0f, 1100f, 1080f, 1920f, scrim)
                cardBg(60f, 1480f, 960f, 300f, 48f, dark = false)
                if (art != null) c.drawBitmap(rounded(art, 200, 32f), 100f, 1530f, null)
                val tp = paint(48f, white, bold = true)
                c.drawText(ellip(song.title, tp, 560f), 330f, 1590f, tp)
                val ap = paint(32f, Color.parseColor("#D8D8DC"))
                c.drawText(ellip(song.artist, ap, 560f), 330f, 1645f, ap)
                heart(950f, 1560f, 26f, accent)
                progress(330f, 1700f, 560f, pos.toFloat() / dur, Color.argb(70, 255, 255, 255))
                val tm = paint(25f, Color.parseColor("#D8D8DC"))
                c.drawText(timeText, 330f, 1752f, tm)
            }

            3 -> { // ── Polaroid: foto dalam bingkai putih + caption ──
                c.drawColor(Color.argb(170, 8, 8, 10))
                c.save()
                c.rotate(2f, 540f, 860f)
                c.drawRoundRect(RectF(154f, 314f, 944f, 1324f), 10f, 10f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 0, 0) })
                c.drawRect(140f, 300f, 940f, 1310f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5F2EC") })
                val inner = when {
                    photo != null -> coverCrop(photo, 720, 720)
                    art != null -> coverCrop(art, 720, 720)
                    else -> null
                }
                if (inner != null) c.drawBitmap(inner, 180f, 340f, null)
                else c.drawRect(180f, 340f, 900f, 1060f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A2C") })
                val tp = paint(50f, Color.parseColor("#1A1A1A"), bold = true, italic = true)
                val title = ellip(song.title, tp, 700f)
                c.drawText(title, (1080f - tp.measureText(title)) / 2f, 1160f, tp)
                val ap = paint(32f, Color.parseColor("#6E6A63"))
                val artist = ellip(song.artist, ap, 700f)
                c.drawText(artist, (1080f - ap.measureText(artist)) / 2f, 1222f, ap)
                progress(240f, 1262f, 600f, pos.toFloat() / dur, Color.parseColor("#D8D2C6"))
                c.restore()
            }

            4 -> { // ── Tipografi: judul raksasa di bawah ──
                val scrim = Paint().apply {
                    shader = LinearGradient(0f, 900f, 0f, 1920f,
                        Color.TRANSPARENT, Color.argb(220, 0, 0, 0), Shader.TileMode.CLAMP)
                }
                c.drawRect(0f, 900f, 1080f, 1920f, scrim)
                val ap = paint(34f, accent, spacing = 0.18f)
                c.drawText(song.artist.uppercase(), 70f, 1480f, ap)
                val tp = paint(92f, white, bold = true)
                val words = song.title.split(" ")
                var line = ""
                var y = 1580f
                val lines = ArrayList<String>()
                for (word in words) {
                    val test = if (line.isEmpty()) word else "$line $word"
                    if (tp.measureText(test) > 940f && line.isNotEmpty()) { lines.add(line); line = word }
                    else line = test
                    if (lines.size == 2) break
                }
                if (lines.size < 2 && line.isNotEmpty()) lines.add(line)
                for (l in lines.take(2)) {
                    c.drawText(ellip(l, tp, 940f), 70f, y, tp)
                    y += 104f
                }
                heart(980f, 1470f, 30f, accent)
                progress(70f, 1780f, 940f, pos.toFloat() / dur, Color.argb(60, 255, 255, 255))
                val tm = paint(27f, gray)
                c.drawText(timeText, 70f, 1844f, tm)
            }

            else -> { // ── Vinyl: piringan hitam + strip lagu ──
                c.drawColor(Color.argb(150, 8, 8, 10))
                val cx = 540f
                val cy = 780f
                val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0C0C0E") }
                c.drawCircle(cx, cy, 400f, disc)
                val groove = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E1E22")
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                for (r in 180..390 step 18) c.drawCircle(cx, cy, r.toFloat(), groove)
                if (art != null) {
                    val label = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
                    val lc = Canvas(label)
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG)
                    lp.shader = BitmapShader(coverCrop(art, 300, 300), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    lc.drawCircle(150f, 150f, 150f, lp)
                    c.drawBitmap(label, cx - 150f, cy - 150f, null)
                }
                c.drawCircle(cx, cy, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#08080A") })
                cardBg(140f, 1300f, 800f, 260f, 40f, dark = true)
                val tp = paint(46f, white, bold = true)
                c.drawText(ellip(song.title, tp, 680f), 190f, 1380f, tp)
                val ap = paint(31f, gray)
                c.drawText(ellip(song.artist, ap, 680f), 190f, 1432f, ap)
                progress(190f, 1480f, 600f, pos.toFloat() / dur, Color.argb(50, 255, 255, 255))
                val tm = paint(25f, gray)
                c.drawText(timeText, 800f, 1490f, tm)
                heart(880f, 1360f, 24f, accent)
            }
        }
        bmp
    }

    private fun coverCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val sw = (w / scale).toInt().coerceAtMost(src.width)
        val sh = (h / scale).toInt().coerceAtMost(src.height)
        val x = ((src.width - sw) / 2).coerceAtLeast(0)
        val y = ((src.height - sh) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(src, x, y, sw, sh)
        return Bitmap.createScaledBitmap(cropped, w, h, true)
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
