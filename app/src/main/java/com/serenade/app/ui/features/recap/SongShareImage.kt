package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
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
import androidx.core.graphics.ColorUtils
import com.serenade.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SongShareImage {
    suspend fun render(context: Context, song: Song, accent: Int): Bitmap = withContext(Dispatchers.IO) {
        val width = 1080f
        val height = 1920f
        val accentColor = accent or (0xFF shl 24)
        val cardStyle = ShareCardStyle(accent)

        // Upgrade thumbnail URL to highest resolution possible
        val rawThumb = song.thumbnail
        val thumbUrl = when {
            rawThumb.isNotBlank() -> {
                var u = rawThumb
                if (u.contains("=w") && u.contains("-h")) {
                    u = u.replaceFirst(Regex("=w\\d+-h\\d+[^/]*"), "=w1200-h1200-l90-rj")
                } else if (u.contains("=s") && !u.contains("=s1200")) {
                    u = u.replaceFirst(Regex("=s\\d+[^/]*"), "=s1200")
                }
                u
            }
            song.videoId.isNotBlank() && !song.videoId.startsWith("ne:") && song.localUri.isBlank() ->
                "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg"
            else -> ""
        }
        val artwork = cardStyle.artwork(context, thumbUrl, 1080)

        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // ── 1. Latar Belakang Hangat Bernuansa Glassmorphism ──
        val bgStart = Color.rgb(246, 243, 238)
        val bgEnd = Color.rgb(234, 228, 220)
        paint.shader = LinearGradient(0f, 0f, width, height, bgStart, bgEnd, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null

        // Glow aksen dinamis di background
        paint.color = ColorUtils.setAlphaComponent(accentColor, 28)
        canvas.drawCircle(width * 0.88f, height * 0.12f, width * 0.55f, paint)
        paint.color = ColorUtils.setAlphaComponent(accentColor, 18)
        canvas.drawCircle(width * 0.15f, height * 0.82f, width * 0.45f, paint)

        // ── 2. Kartu Player Melayang Utama ──
        val cardMargin = 72f
        val cardWidth = width - cardMargin * 2f
        val cardTop = 130f
        val cardHeight = 1580f
        val cardRect = RectF(cardMargin, cardTop, cardMargin + cardWidth, cardTop + cardHeight)
        val cardRadius = 44f

        // Multi-layer drop shadow
        val shadow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(14, 0, 0, 0) }
        val shadow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(22, 0, 0, 0) }
        val shadow3 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 0, 0, 0) }
        canvas.drawRoundRect(RectF(cardRect.left - 12f, cardRect.top + 24f, cardRect.right + 12f, cardRect.bottom + 36f), cardRadius, cardRadius, shadow1)
        canvas.drawRoundRect(RectF(cardRect.left - 6f, cardRect.top + 12f, cardRect.right + 6f, cardRect.bottom + 22f), cardRadius, cardRadius, shadow2)
        canvas.drawRoundRect(RectF(cardRect.left - 2f, cardRect.top + 4f, cardRect.right + 2f, cardRect.bottom + 10f), cardRadius, cardRadius, shadow3)

        // Badan kartu putih bersih
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardPaint)

        // Border halus kartu
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(25, 0, 0, 0)
        }
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

        val pad = 48f
        val innerWidth = cardWidth - pad * 2f

        // ── Header Kartu: Status "NOW PLAYING" & Titik Glowing ──
        val headerY = cardRect.top + 52f
        val headerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(cardRect.left + pad + 6f, headerY - 5f, 5.5f, headerDotPaint)

        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(130, 122, 115)
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("NOW PLAYING", cardRect.left + pad + 24f, headerY, headerTextPaint)

        // ── 3. Artwork Album Persegi Rounded ──
        val artTop = headerY + 28f
        val artSize = innerWidth
        val artRect = RectF(cardRect.left + pad, artTop, cardRect.right - pad, artTop + artSize)

        cardStyle.cover(canvas, artwork, artRect, 32f)
        val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(20, 0, 0, 0)
        }
        canvas.drawRoundRect(artRect, 32f, 32f, artBorder)

        // ── 4. Judul Lagu & Artis & Ikon Heart Vektor ──
        val textTop = artRect.bottom + 62f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 23, 22)
            textSize = 46f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(112, 104, 98)
            textSize = 28f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }

        val maxTextWidth = innerWidth - 72f
        canvas.drawText(
            TextUtils.ellipsize(song.title, titlePaint, maxTextWidth, TextUtils.TruncateAt.END).toString(),
            cardRect.left + pad,
            textTop,
            titlePaint,
        )
        canvas.drawText(
            TextUtils.ellipsize(song.artist, artistPaint, maxTextWidth, TextUtils.TruncateAt.END).toString(),
            cardRect.left + pad,
            textTop + 48f,
            artistPaint,
        )

        // Gambar Vektor Ikon Heart (bukan emotikon teks)
        val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        drawVectorHeart(canvas, cardRect.right - pad - 16f, textTop - 12f, 28f, heartPaint)

        // ── 5. Bilah Timeline / Progress Bar ──
        val seekY = textTop + 120f
        val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(235, 230, 225)
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        val barPlayed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        val playedProgress = innerWidth * 0.42f
        canvas.drawLine(cardRect.left + pad, seekY, cardRect.right - pad, seekY, barTrack)
        canvas.drawLine(cardRect.left + pad, seekY, cardRect.left + pad + playedProgress, seekY, barPlayed)

        // Thumb scrubber lingkaran
        val thumbCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(cardRect.left + pad + playedProgress, seekY, 9f, thumbCircle)

        // Label Waktu Lagu
        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(150, 142, 135)
            textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val timeY = seekY + 34f
        canvas.drawText("1:18", cardRect.left + pad, timeY, timePaint)
        val remTime = if (song.durationSec > 78) {
            val rem = song.durationSec - 78
            "-${rem / 60}:${(rem % 60).toString().padStart(2, '0')}"
        } else "-2:36"
        timePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(remTime, cardRect.right - pad, timeY, timePaint)

        // ── 6. Tombol Kontrol Musik Vektor Bersih (Tanpa Emot) ──
        val ctrlY = timeY + 110f
        val step = innerWidth / 4f
        val x0 = cardRect.left + pad

        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 40, 36)
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val iconMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(150, 142, 135)
            style = Paint.Style.STROKE
            strokeWidth = 2.8f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // 1. Shuffle icon
        drawVectorShuffle(canvas, x0, ctrlY, 26f, iconMutedPaint)
        // 2. Previous icon
        drawVectorPrevious(canvas, x0 + step, ctrlY, 30f, iconPaint)

        // 3. Play button: badge lingkaran dengan ikon segitiga bersih di tengah
        val playBtnRadius = 40f
        val playBtnCenter = x0 + step * 2f
        val playBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(playBtnCenter, ctrlY, playBtnRadius, playBtnPaint)
        val playIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        drawVectorPlay(canvas, playBtnCenter + 2f, ctrlY, 24f, playIconPaint)

        // 4. Next icon
        drawVectorNext(canvas, x0 + step * 3f, ctrlY, 30f, iconPaint)
        // 5. Repeat icon
        drawVectorRepeat(canvas, x0 + step * 4f, ctrlY, 26f, iconMutedPaint)

        // ── 7. Watermark Branding Kapsul Serenade Vektor Bersih ──
        val pillWidth = 280f
        val pillHeight = 62f
        val pillLeft = (width - pillWidth) / 2f
        val pillTop = height - 140f
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)

        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(pillRect, 31f, 31f, pillBg)

        val pillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = Color.argb(35, 0, 0, 0)
        }
        canvas.drawRoundRect(pillRect, 31f, 31f, pillBorder)

        // Waveform audio visualizer vektor
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
            strokeCap = Paint.Cap.ROUND
        }
        val waveX = pillRect.left + 36f
        val waveY = pillRect.centerY()
        canvas.drawLine(waveX - 12f, waveY - 6f, waveX - 12f, waveY + 6f, wavePaint)
        canvas.drawLine(waveX - 6f, waveY - 12f, waveX - 6f, waveY + 12f, wavePaint)
        canvas.drawLine(waveX, waveY - 18f, waveX, waveY + 18f, wavePaint)
        canvas.drawLine(waveX + 6f, waveY - 10f, waveX + 6f, waveY + 10f, wavePaint)
        canvas.drawLine(waveX + 12f, waveY - 5f, waveX + 12f, waveY + 5f, wavePaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 38, 35)
            textSize = 21f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.16f
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("SERENADE", waveX + 26f, pillRect.centerY() + 7.5f, brandPaint)

        bitmap
    }

    private fun drawVectorHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            val s = size * 0.5f
            moveTo(cx, cy + s * 0.8f)
            cubicTo(cx - s * 1.3f, cy, cx - s * 1.3f, cy - s * 1.1f, cx, cy - s * 0.4f)
            cubicTo(cx + s * 1.3f, cy - s * 1.1f, cx + s * 1.3f, cy, cx, cy + s * 0.8f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawVectorPlay(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            val half = size * 0.5f
            moveTo(cx - half * 0.7f, cy - half)
            lineTo(cx + half * 0.9f, cy)
            lineTo(cx - half * 0.7f, cy + half)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawVectorPrevious(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            val half = size * 0.5f
            // Left vertical line
            moveTo(cx - half, cy - half * 0.85f)
            lineTo(cx - half, cy + half * 0.85f)
            // Leftward triangle
            moveTo(cx + half, cy - half * 0.85f)
            lineTo(cx - half * 0.4f, cy)
            lineTo(cx + half, cy + half * 0.85f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawVectorNext(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val path = Path().apply {
            val half = size * 0.5f
            // Right vertical line
            moveTo(cx + half, cy - half * 0.85f)
            lineTo(cx + half, cy + half * 0.85f)
            // Rightward triangle
            moveTo(cx - half, cy - half * 0.85f)
            lineTo(cx + half * 0.4f, cy)
            lineTo(cx - half, cy + half * 0.85f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawVectorShuffle(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val half = size * 0.5f
        val path = Path().apply {
            moveTo(cx - half, cy - half * 0.5f)
            cubicTo(cx - half * 0.2f, cy - half * 0.5f, cx + half * 0.2f, cy + half * 0.5f, cx + half, cy + half * 0.5f)
            moveTo(cx - half, cy + half * 0.5f)
            cubicTo(cx - half * 0.2f, cy + half * 0.5f, cx + half * 0.2f, cy - half * 0.5f, cx + half, cy - half * 0.5f)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawVectorRepeat(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
        val half = size * 0.5f
        val rect = RectF(cx - half, cy - half * 0.75f, cx + half, cy + half * 0.75f)
        canvas.drawRoundRect(rect, 6f, 6f, paint)
    }
}
