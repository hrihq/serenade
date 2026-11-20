package com.serenade.app.ui.features.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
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
import com.serenade.app.R
import com.serenade.app.data.PlayEvent
import com.serenade.app.data.RecapPeriod
import com.serenade.app.data.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Render recap sebagai gambar story 1080×1920 — gaya Wrapped:
 * hitam pekat, alur vinyl samar, statistik 3 kolom, top 5 lagu dengan
 * artwork moody, footer ucapan. Siap kirim ke Instagram / WhatsApp.
 */
object RecapShareImage {

    // Bentuk hati 24×24 (kurva kubik, tanpa PathParser yang restricted).
    private val HEART: Path = Path().apply {
        moveTo(12f, 21.35f)
        cubicTo(6.5f, 16.5f, 2f, 12.8f, 2f, 8.5f)
        cubicTo(2f, 5.4f, 4.4f, 3f, 7.5f, 3f)
        cubicTo(9.2f, 3f, 10.9f, 3.8f, 12f, 5.1f)
        cubicTo(13.1f, 3.8f, 14.8f, 3f, 16.5f, 3f)
        cubicTo(19.6f, 3f, 22f, 5.4f, 22f, 8.5f)
        cubicTo(22f, 12.8f, 17.5f, 16.5f, 12f, 21.35f)
        close()
    }

    fun periodLabel(period: RecapPeriod): String = when (period) {
        RecapPeriod.MONTH -> "Bulan ini"
        RecapPeriod.YEAR -> "Tahun ${Stats.currentYear()}"
        RecapPeriod.ALL -> "Sepanjang waktu"
    }

    private fun periodRight(period: RecapPeriod): String = when (period) {
        RecapPeriod.MONTH -> SimpleDateFormat("MMMM", Locale("id")).format(System.currentTimeMillis())
        else -> Stats.currentYear().toString()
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
        val plays = Stats.totalPlays(filtered)
        val minutes = Stats.realMinutes(listenTotalMs, listenMonths, period)
        val artists = Stats.uniqueArtists(filtered)
        val top = Stats.topSongs(filtered, 5)

        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val white = Color.WHITE
        val gray = Color.parseColor("#8A8A8E")
        val dim = Color.parseColor("#6E6E73")

        c.drawColor(Color.parseColor("#080808"))

        // Alur vinyl samar di kanan atas & kanan bawah.
        val groove = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#161616")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        for (r in 320..760 step 44) c.drawCircle(1180f, -120f, r.toFloat(), groove)
        for (r in 300..700 step 44) c.drawCircle(1200f, 2080f, r.toFloat(), groove)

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

        // Header: logo + nama kiri, periode kanan.
        val logo = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.serenade_icon)
        }.getOrNull()
        if (logo != null) c.drawBitmap(rounded(logo, 64, 16f), 72f, 84f, null)
        c.drawText("Serenade", 156f, 128f, paint(36f, white))
        val right = periodRight(period)
        val rp = paint(32f, gray, spacing = 0.2f)
        c.drawText(right, 1008f - rp.measureText(right), 126f, rp)

        // Hero.
        c.drawText("Your Music", 72f, 330f, paint(34f, gray))
        val hero = if (period == RecapPeriod.MONTH) "Recap" else "Wrapped"
        c.drawText(hero, 66f, 500f, paint(150f, white, bold = true))
        val tagline = if (period == RecapPeriod.MONTH) {
            "A month of music, in your own way."
        } else {
            "A year of music, in your own way."
        }
        c.drawText(tagline, 72f, 576f, paint(30f, gray))

        // Statistik 3 kolom + pembatas vertikal.
        val timeValue = if (minutes >= 60) "${minutes / 60}h" else "${minutes}m"
        val timeLabel = if (minutes >= 60) "Jam mendengarkan" else "Menit mendengarkan"
        fun stat(x: Float, value: String, label: String) {
            c.drawText(value, x, 800f, paint(72f, white, bold = true))
            c.drawText(label, x, 852f, paint(28f, gray))
        }
        stat(72f, "$plays", "Lagu diputar")
        stat(400f, timeValue, timeLabel)
        stat(728f, "$artists", "Artis favorit")
        val vdiv = Paint().apply { color = Color.parseColor("#26262A") }
        c.drawRect(372f, 736f, 373f, 860f, vdiv)
        c.drawRect(700f, 736f, 701f, 860f, vdiv)

        val hdiv = Paint().apply { color = Color.parseColor("#222222") }
        c.drawRect(72f, 920f, 1008f, 922f, hdiv)

        // Top 5 lagu.
        c.drawText("TOP 5 LAGU", 72f, 992f, paint(30f, gray, spacing = 0.18f))
        if (top.isEmpty()) {
            val empty = paint(34f, dim)
            val msg = "Belum ada riwayat putar"
            c.drawText(msg, (w - empty.measureText(msg)) / 2f, 1250f, empty)
        } else {
            // Artwork moody: desaturasi + sedikit lebih gelap.
            val cm = ColorMatrix().apply { setSaturation(0.55f) }
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.9f, 0f, 0f, 0f, 0f,
                        0f, 0.9f, 0f, 0f, 0f,
                        0f, 0f, 0.9f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            val moody = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
            val titlePaint = paint(38f, white, bold = true)
            val artistPaint = paint(29f, gray)
            val countPaint = paint(34f, gray)
            var y = 1030f
            for ((i, pair) in top.withIndex()) {
                val (song, count) = pair
                c.drawText("${i + 1}", 72f, y + 66f, paint(44f, if (i == 0) accent else dim, bold = true))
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
                    c.drawBitmap(rounded(art, 108, 22f), 136f, y + 10f, moody)
                } else {
                    val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A2C") }
                    c.drawRoundRect(RectF(136f, y + 10f, 244f, y + 118f), 22f, 22f, ph)
                }
                val title = TextUtils.ellipsize(song.title, TextPaint(titlePaint), 520f, TextUtils.TruncateAt.END).toString()
                c.drawText(title, 272f, y + 52f, titlePaint)
                val artist = TextUtils.ellipsize(song.artist, TextPaint(artistPaint), 520f, TextUtils.TruncateAt.END).toString()
                c.drawText(artist, 272f, y + 96f, artistPaint)
                val cnt = "${count}x"
                c.drawText(cnt, 1008f - countPaint.measureText(cnt), y + 72f, countPaint)
                y += 142f
            }
        }

        // Footer: garis + ucapan + hati kecil.
        c.drawRect(72f, 1780f, 1008f, 1782f, hdiv)
        val foot = paint(30f, gray)
        val msg = "Thanks for being part of Serenade"
        val tw = foot.measureText(msg)
        val tx = (w - tw - 44f) / 2f
        c.drawText(msg, tx, 1848f, foot)
        val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val m = Matrix().apply {
            setScale(1.5f, 1.5f)
            postTranslate(tx + tw + 16f, 1820f)
        }
        val hp = Path(HEART)
        hp.transform(m)
        c.drawPath(hp, heartPaint)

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
     * Bagikan gambar. [targetPackage] null = chooser sistem;
     * "com.instagram.android" / "com.whatsapp" = langsung ke app bila ada.
     */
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