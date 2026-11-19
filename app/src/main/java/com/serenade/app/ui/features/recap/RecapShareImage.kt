package com.serenade.app.ui.features.recap

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.RecapPeriod
import com.serenade.app.data.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Render recap sebagai gambar story 1080×1920 (rasio 9:16) lewat Canvas —
 * siap dibagikan ke Instagram / WhatsApp. Bukan screenshot UI: komposisi
 * dirancang khusus untuk story (brand, judul, statistik, lagu teratas).
 */
object RecapShareImage {

    fun periodLabel(period: RecapPeriod): String = when (period) {
        RecapPeriod.MONTH -> "Bulan ini"
        RecapPeriod.YEAR -> "Tahun ${Stats.currentYear()}"
        RecapPeriod.ALL -> "Sepanjang waktu"
    }

    suspend fun render(
        context: Context,
        events: List<PlayEvent>,
        period: RecapPeriod,
        accent: Int,
    ): Bitmap = withContext(Dispatchers.IO) {
        val filtered = Stats.filter(events, period)
        val plays = Stats.totalPlays(filtered)
        val minutes = Stats.totalMinutes(filtered)
        val artists = Stats.uniqueArtists(filtered)
        val top = Stats.topSongs(filtered, 5)

        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val white = Color.WHITE
        val gray = Color.parseColor("#9A9A9E")
        val accentSoft = (accent and 0x00FFFFFF) or 0x33000000

        // Latar gelap + glow aksen lembut di atas.
        c.drawColor(Color.parseColor("#0B0B0F"))
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                540f, 360f, 820f,
                intArrayOf(accentSoft, 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glow)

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

        // Brand
        c.drawText("S E R E N A D E", 72f, 130f, paint(34f, gray, spacing = 0.1f))

        // Judul
        c.drawText("Recap", 72f, 310f, paint(120f, white, bold = true))
        c.drawText(periodLabel(period), 72f, 385f, paint(46f, accent))

        // Statistik: tiga kolom
        fun stat(x: Float, value: String, label: String) {
            c.drawText(value, x, 560f, paint(76f, white, bold = true))
            c.drawText(label, x, 615f, paint(32f, gray))
        }
        stat(72f, "$plays", "lagu diputar")
        stat(430f, "$minutes", "menit didengar")
        stat(800f, "$artists", "artis")

        // Pembatas
        val div = Paint().apply { color = Color.parseColor("#26262A") }
        c.drawRect(72f, 680f, 1008f, 682f, div)

        // Lagu teratas
        c.drawText("LAGU TERATAS", 72f, 770f, paint(32f, gray, spacing = 0.14f))
        var y = 820f
        val rowH = 176f
        val titlePaint = paint(44f, white, bold = true)
        val artistPaint = paint(32f, gray)
        val countPaint = paint(36f, accent, bold = true)
        for ((i, pair) in top.withIndex()) {
            val (song, count) = pair
            val artSize = 132f
            val artX = 72f
            val artY = y + 12f
            // Artwork (rounded) atau placeholder.
            val art = runCatching {
                Coil.imageLoader(context).execute(
                    ImageRequest.Builder(context)
                        .data(song.thumbnail)
                        .allowHardware(false)
                        .size(160)
                        .build(),
                ).drawable?.toBitmap()
            }.getOrNull()
            if (art != null) {
                c.drawBitmap(rounded(art, artSize.toInt(), 30f), artX, artY, null)
            } else {
                val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A2C") }
                c.drawRoundRect(RectF(artX, artY, artX + artSize, artY + artSize), 30f, 30f, ph)
            }
            // Peringkat
            c.drawText("${i + 1}", 236f, y + 66f, paint(36f, if (i == 0) accent else gray, bold = true))
            // Judul + artis (ellipsis)
            val tp = TextPaint(titlePaint)
            val title = TextUtils.ellipsize(song.title, tp, 640f, TextUtils.TruncateAt.END).toString()
            c.drawText(title, 300f, y + 66f, titlePaint)
            val ap = TextPaint(artistPaint)
            val artist = TextUtils.ellipsize(song.artist, ap, 640f, TextUtils.TruncateAt.END).toString()
            c.drawText(artist, 300f, y + 118f, artistPaint)
            // Jumlah putar (kanan)
            val cnt = "$count×"
            val cw = countPaint.measureText(cnt)
            c.drawText(cnt, 1008f - cw, y + 92f, countPaint)
            y += rowH
        }

        // Footer
        c.drawText("Dibuat dengan Serenade", 72f, 1800f, paint(32f, gray))
        c.drawText("Musik dari YouTube Music", 72f, 1850f, paint(28f, Color.parseColor("#6E6E73")))

        bmp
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

    /**
     * Bagikan gambar. [targetPackage] null = chooser sistem (semua app);
     * "com.instagram.android" / "com.whatsapp" = langsung ke app tersebut
     * bila terpasang (jatuh kembali ke chooser bila tidak ada).
     */
    fun share(context: Context, bmp: Bitmap, targetPackage: String?) {
        val dir = File(context.cacheDir, "recap")
        dir.mkdirs()
        val file = File(dir, "serenade-recap.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Recap musik saya dari Serenade")
            clipData = ClipData.newRawUri("Recap Serenade", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val target = targetPackage?.takeIf {
            runCatching { context.packageManager.getLaunchIntentForPackage(it) != null }.getOrDefault(false)
        }
        val intent = if (target != null) {
            send.setPackage(target)
        } else {
            Intent.createChooser(send, "Bagikan recap")
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}