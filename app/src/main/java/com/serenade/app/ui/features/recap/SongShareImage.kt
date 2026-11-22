package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import com.serenade.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SongShareImage {
    suspend fun render(context: Context, song: Song, accent: Int): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080f
        val height = 1920f
        val accentColor = accent or (0xFF shl 24)
        val style = ShareCardStyle(accent)

        val thumbUrl = song.thumbnail.ifBlank {
            if (song.videoId.isNotBlank() && !song.videoId.startsWith("ne:") && song.localUri.isBlank()) {
                "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg"
            } else ""
        }
        val artwork = style.artwork(context, thumbUrl, 900)

        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // ── 1. Latar Belakang Hangat Minimalis (Aesthetic Cream) ──
        val bgStart = Color.rgb(247, 244, 239)
        val bgEnd = Color.rgb(238, 233, 226)
        paint.shader = LinearGradient(0f, 0f, width, height, bgStart, bgEnd, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null

        // Pendar lembut warna aksen di sudut kanan atas
        paint.color = ColorUtils.setAlphaComponent(accentColor, 20)
        canvas.drawCircle(width * 0.85f, height * 0.14f, width * 0.45f, paint)

        // ── 2. Kartu Player Melayang (Floating White Card) ──
        val cardMargin = 96f
        val cardWidth = width - cardMargin * 2f
        val cardTop = 230f
        val cardHeight = 1360f
        val cardRect = RectF(cardMargin, cardTop, cardMargin + cardWidth, cardTop + cardHeight)
        val cardRadius = 38f

        // Multi-layer bayangan lembut (soft realistic drop shadow)
        val shadow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(16, 0, 0, 0) }
        val shadow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 0, 0, 0) }
        val shadow3 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(20, 0, 0, 0) }
        canvas.drawRoundRect(RectF(cardRect.left - 10f, cardRect.top + 20f, cardRect.right + 10f, cardRect.bottom + 32f), cardRadius, cardRadius, shadow1)
        canvas.drawRoundRect(RectF(cardRect.left - 6f, cardRect.top + 10f, cardRect.right + 6f, cardRect.bottom + 20f), cardRadius, cardRadius, shadow2)
        canvas.drawRoundRect(RectF(cardRect.left - 2f, cardRect.top + 4f, cardRect.right + 2f, cardRect.bottom + 10f), cardRadius, cardRadius, shadow3)

        // Badan kartu putih bersih
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)

        // Garis tepi kartu halus
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 1.5f
            this.color = Color.argb(22, 0, 0, 0)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

        val pad = 46f
        val innerWidth = cardWidth - pad * 2f

        // ── 3. Artwork Album Persegi Rounded ──
        val artTop = cardRect.top + pad
        val artSize = innerWidth
        val artRect = RectF(cardRect.left + pad, artTop, cardRect.right - pad, artTop + artSize)

        style.cover(canvas, artwork, artRect, 28f)
        val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 1.5f
            this.color = Color.argb(22, 0, 0, 0)
        }
        canvas.drawRoundRect(artRect, 28f, 28f, artBorder)

        // ── 4. Judul Lagu & Artis ──
        val textTop = artRect.bottom + 42f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(26, 23, 22)
            this.textSize = 42f
            this.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            this.textAlign = Paint.Align.LEFT
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(118, 110, 105)
            this.textSize = 26f
            this.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            this.textAlign = Paint.Align.LEFT
        }

        val maxTextWidth = innerWidth - 64f
        canvas.drawText(TextUtils.ellipsize(song.title, titlePaint, maxTextWidth, TextUtils.TruncateAt.END).toString(), cardRect.left + pad, textTop, titlePaint)
        canvas.drawText(TextUtils.ellipsize(song.artist, artistPaint, maxTextWidth, TextUtils.TruncateAt.END).toString(), cardRect.left + pad, textTop + 44f, artistPaint)

        // Ikon hati di kanan sejajar judul
        val heartPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(168, 160, 153)
            this.textSize = 38f
            this.textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("♡", cardRect.right - pad, textTop - 2f, heartPaint)

        // ── 5. Bilah Timeline / Seekbar ──
        val seekY = textTop + 104f
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(232, 228, 223)
            this.strokeWidth = 5f
            this.strokeCap = Paint.Cap.ROUND
        }
        val barPlayed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(32, 28, 26)
            this.strokeWidth = 5f
            this.strokeCap = Paint.Cap.ROUND
        }
        val playedProgress = innerWidth * 0.38f
        canvas.drawLine(cardRect.left + pad, seekY, cardRect.right - pad, seekY, barTrack)
        canvas.drawLine(cardRect.left + pad, seekY, cardRect.left + pad + playedProgress, seekY, barPlayed)

        // Lingkaran thumb scrubber
        val thumbCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 28, 26) }
        canvas.drawCircle(cardRect.left + pad + playedProgress, seekY, 7f, thumbCircle)

        // Waktu lagu
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(156, 148, 141)
            this.textSize = 20f
        }
        val timeY = seekY + 30f
        canvas.drawText("0:24", cardRect.left + pad, timeY, timePaint)
        val remTime = if (song.durationSec > 24) {
            val rem = song.durationSec - 24
            "-${rem / 60}:${(rem % 60).toString().padStart(2, '0')}"
        } else "-3:12"
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(remTime, cardRect.right - pad, timeY, timePaint)

        // ── 6. Tombol Kontrol Pemutar Musik (5 Tombol Rata Seimbang) ──
        val ctrlY = timeY + 84f
        val btnSecondary = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(138, 130, 123)
            this.textSize = 34f
            this.textAlign = Paint.Align.CENTER
        }
        val btnPrimary = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(32, 28, 26)
            this.textSize = 42f
            this.textAlign = Paint.Align.CENTER
        }

        val step = innerWidth / 4f
        val x0 = cardRect.left + pad
        // 1. Shuffle
        canvas.drawText("⇄", x0, ctrlY, btnSecondary)
        // 2. Previous
        canvas.drawText("⏮", x0 + step, ctrlY, btnPrimary)
        // 3. Play
        val playPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(32, 28, 26)
            this.textSize = 48f
            this.textAlign = Paint.Align.CENTER
        }
        canvas.drawText("▶", x0 + step * 2f, ctrlY + 2f, playPaint)
        // 4. Next
        canvas.drawText("⏭", x0 + step * 3f, ctrlY, btnPrimary)
        // 5. Repeat
        canvas.drawText("🔁", x0 + step * 4f, ctrlY, btnSecondary)

        // ── 7. Watermark Branding Kapsul Serenade di Bawah Poster ──
        val pillWidth = 230f
        val pillHeight = 52f
        val pillLeft = (width - pillWidth) / 2f
        val pillTop = height - 80f
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)

        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 255, 255, 255) }
        canvas.drawRoundRect(pillRect, 26f, 26f, pillBg)

        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            this.strokeWidth = 1.5f
            this.color = Color.argb(35, 0, 0, 0)
        }
        canvas.drawRoundRect(pillRect, 26f, 26f, pillBorder)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.rgb(64, 56, 51)
            this.textSize = 21f
            this.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            this.textAlign = Paint.Align.CENTER
        }
        canvas.drawText("♫ Serenade", pillRect.centerX(), pillRect.centerY() + 7f, brandPaint)

        bitmap
    }
}
