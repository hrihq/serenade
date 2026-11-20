package com.serenade.app.ui.features.story

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.serenade.app.data.Song

/**
 * Render kartu musik melayang dengan efek depth:
 *   latar foto → kartu-kartu (rotasi + bayangan = kesan 3D) → orang
 *   (hasil segmentasi) di paling depan, sehingga kartu terlihat BERADA
 *   DI BELAKANG objek foto.
 *
 * Koordinat kartu normalized (0..1) supaya preview & ekspor 1080×1920
 * memakai layout yang sama persis.
 */
object DepthCardRenderer {

    /** Posisi bisa digeser (drag) — state Compose agar preview live. */
    class CardItem(
        val song: Song,
        cx: Float,
        cy: Float,
        val rot: Float,
        val scale: Float,
    ) {
        var cx by mutableStateOf(cx)
        var cy by mutableStateOf(cy)
    }

    // Ukuran dasar kartu pada kanvas 1080 lebar.
    const val CARD_W = 760f
    const val CARD_H = 230f

    /** Slot default: menyebar di sekeliling objek (seperti referensi). */
    val SLOTS = listOf(
        floatArrayOf(0.30f, 0.26f, -6f, 0.92f),
        floatArrayOf(0.72f, 0.40f, 5f, 1.0f),
        floatArrayOf(0.27f, 0.56f, -4f, 0.95f),
        floatArrayOf(0.71f, 0.70f, 6f, 0.90f),
        floatArrayOf(0.48f, 0.84f, -3f, 0.86f),
    )

    fun render(
        base: Bitmap,
        person: Bitmap?,
        cards: List<CardItem>,
        arts: Map<String, Bitmap>,
        accent: Int,
        w: Int,
        h: Int,
        cardStyle: Int = 0,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawBitmap(Bitmap.createScaledBitmap(base, w, h, true), 0f, 0f, null)
        c.drawColor(Color.argb(46, 0, 0, 0))
        val s = w / 1080f
        for (card in cards) {
            drawCard(c, card, arts[card.song.videoId], accent, s, w.toFloat(), h.toFloat(), cardStyle)
        }
        if (person != null) {
            c.drawBitmap(Bitmap.createScaledBitmap(person, w, h, true), 0f, 0f, null)
        }
        return bmp
    }

    /** Komposit orang: foto asli dipotong mask alpha (DST_IN). */
    fun personOverlay(base: Bitmap, mask: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(base, 0f, 0f, null)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        c.drawBitmap(mask, 0f, 0f, p)
        return out
    }

    private fun drawCard(
        c: Canvas,
        card: CardItem,
        art: Bitmap?,
        accent: Int,
        s: Float,
        w: Float,
        h: Float,
        cardStyle: Int,
    ) {
        val cfg = when (cardStyle) {
            1 -> // Glass: semi-transparent white card.
                intArrayOf(Color.argb(72, 255, 255, 255), Color.WHITE, Color.parseColor("#D8D8DE"),
                    Color.argb(92, 255, 255, 255), Color.argb(52, 255, 255, 255), Color.WHITE, Color.argb(80, 0, 0, 0))
            2 -> // Clean: solid light card, dark text.
                intArrayOf(Color.parseColor("#F4F4F6"), Color.parseColor("#121214"), Color.parseColor("#7A7A80"),
                    Color.argb(30, 0, 0, 0), Color.argb(46, 0, 0, 0), Color.argb(120, 0, 0, 0), Color.argb(110, 0, 0, 0))
            3 -> // Aksen: accent-colored card, white text.
                intArrayOf(accent, Color.WHITE, Color.argb(220, 255, 255, 255), Color.argb(80, 255, 255, 255), Color.WHITE, Color.WHITE, Color.argb(90, 0, 0, 0))
            else -> // Glow: current dark card.
                intArrayOf(Color.argb(232, 15, 15, 21), Color.WHITE, Color.parseColor("#A8A8AE"),
                    Color.argb(42, 255, 255, 255), Color.argb(52, 255, 255, 255), accent, Color.argb(100, 0, 0, 0))
        }
        val bgInt = cfg[0]
        val titleInt = cfg[1]
        val subInt = cfg[2]
        val borderInt = cfg[3]
        val trackInt = cfg[4]
        val fillInt = cfg[5]
        val shadowInt = cfg[6]

        c.save()
        c.translate(card.cx * w, card.cy * h)
        c.rotate(card.rot)
        val k = card.scale * s
        c.scale(k, k)

        val hw = CARD_W / 2f
        val hh = CARD_H / 2f

        // Bayangan jatuh → kesan melayang/3D.
        c.drawRoundRect(RectF(-hw + 12f, -hh + 22f, hw + 12f, hh + 22f), 38f, 38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = shadowInt })
        // Badan kartu.
        c.drawRoundRect(RectF(-hw, -hh, hw, hh), 38f, 38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgInt })
        c.drawRoundRect(RectF(-hw, -hh, hw, hh), 38f, 38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderInt
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })

        // Sampul.
        if (art != null) c.drawBitmap(rounded(art, 170, 26f), -hw + 32f, -85f, null)
        else c.drawRoundRect(RectF(-hw + 32f, -85f, -hw + 202f, 85f), 26f, 26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(30, 42, 42, 48) })

        fun paint(size: Float, color: Int, bold: Boolean = false): Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = Typeface.create(if (bold) "sans-serif-black" else "sans-serif-medium", Typeface.NORMAL)
            }

        fun ellip(text: String, p: Paint, maxW: Float): String =
            TextUtils.ellipsize(text, TextPaint(p), maxW, TextUtils.TruncateAt.END).toString()

        val tp = paint(42f, titleInt, bold = true)
        c.drawText(ellip(card.song.title, tp, 430f), -hw + 232f, -22f, tp)
        val ap = paint(28f, subInt)
        c.drawText(ellip(card.song.artist, ap, 430f), -hw + 232f, 24f, ap)

        // Heart.
        heart(c, hw - 52f, -hh + 52f, 22f, fillInt)

        // Kontrol prev / play / next.
        skip(c, -hw + 292f, 74f, 15f, subInt, false)
        play(c, -hw + 368f, 74f, 19f, fillInt)
        skip(c, -hw + 444f, 74f, 15f, subInt, true)

        // Progress + waktu (posisi dummy 38%).
        val dur = if (card.song.durationSec > 0) card.song.durationSec else 225
        val pos = (dur * 0.38f).toInt()
        val trackP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackInt }
        c.drawRoundRect(RectF(-hw + 232f, 96f, hw - 40f, 104f), 4f, 4f, trackP)
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillInt }
        val fw = (hw - 40f - (-hw + 232f)) * (pos.toFloat() / dur)
        c.drawRoundRect(RectF(-hw + 232f, 96f, -hw + 232f + fw, 104f), 4f, 4f, fillP)
        c.drawCircle(-hw + 232f + fw, 100f, 10f, fillP)
        val tm = paint(22f, subInt)
        c.drawText("%d:%02d / %d:%02d".format(pos / 60, pos % 60, dur / 60, dur % 60), hw - 160f, 78f, tm)

        c.restore()
    }

    private fun heart(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Path()
        p.moveTo(cx, cy + 0.9f * r)
        p.cubicTo(cx - 1.4f * r, cy - 0.1f * r, cx - 0.7f * r, cy - 1.1f * r, cx, cy - 0.35f * r)
        p.cubicTo(cx + 0.7f * r, cy - 1.1f * r, cx + 1.4f * r, cy - 0.1f * r, cx, cy + 0.9f * r)
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun play(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Path()
        p.moveTo(cx - r * 0.5f, cy - r)
        p.lineTo(cx + r, cy)
        p.lineTo(cx - r * 0.5f, cy + r)
        p.close()
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun skip(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, forward: Boolean) {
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

    private fun rounded(src: Bitmap, size: Int, radius: Float): Bitmap {
        val scaled = Bitmap.createScaledBitmap(src, size, size, true)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        return out
    }

    fun coverCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val sw = (w / scale).toInt().coerceAtMost(src.width)
        val sh = (h / scale).toInt().coerceAtMost(src.height)
        val x = ((src.width - sw) / 2).coerceAtLeast(0)
        val y = ((src.height - sh) / 2).coerceAtLeast(0)
        return Bitmap.createScaledBitmap(Bitmap.createBitmap(src, x, y, sw, sh), w, h, true)
    }
}
