package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.serenade.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SongShareImage {
    suspend fun render(context: Context, song: Song, accent: Int): Bitmap = withContext(Dispatchers.IO) {
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val style = ShareCardStyle(accent)
        style.background(canvas)
        val label = style.text(27f, style.highlight, bold = true)
        canvas.drawText("MUSIK UNTUK HARI INI", 100f, 184f, label)
        val detail = style.text(27f, style.muted)
        canvas.drawText("Satu lagu, banyak cerita.", 100f, 238f, detail)
        style.panel(canvas, RectF(64f, 300f, 1016f, 1690f), 56f)
        val artwork = style.artwork(context, song.thumbnail, 1000)
        style.cover(canvas, artwork, RectF(108f, 344f, 972f, 1208f), 36f)
        style.title(canvas, song.title, 112f, 1264f, 856, 66f)
        style.line(canvas, song.artist, 112f, 1482f, 856f, style.text(37f, style.muted))
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(style.highlight, 36); strokeWidth = 2f }
        canvas.drawLine(112f, 1534f, 968f, 1534f, divider)
        canvas.drawText("SEDANG DIPUTAR", 112f, 1620f, label)
        if (song.durationSec > 0) {
            val duration = "${song.durationSec / 60}:${(song.durationSec % 60).toString().padStart(2, '0')}"
            canvas.drawText(duration, 968f - detail.measureText(duration), 1620f, detail)
        }
        val footer = "Dengarkan. Rasakan. Ulangi."
        canvas.drawText(footer, (1080f - detail.measureText(footer)) / 2f, 1800f, detail)
        bitmap
    }
}
