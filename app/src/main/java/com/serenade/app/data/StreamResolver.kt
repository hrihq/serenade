package com.serenade.app.data

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.AudioStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resolusi URL stream audio YouTube via NewPipeExtractor.
 *
 * Kenapa library ini: player YouTube 2026 mengembalikan format ter-obfuscate
 * (signature cipher VM + parameter throttling "n"). NewPipeExtractor memuat
 * interpreter JS (Rhino) yang menjalankan fungsi decipher dari base.js asli —
 * diverifikasi live: itag 140/251 direct URL, download ~1.7 MB/s tanpa throttle.
 *
 * URL stream berlaku ~6 jam; di-cache 25 menit per videoId.
 */
object StreamResolver {
    private const val CACHE_TTL_MS = 25 * 60 * 1000L

    private data class Cached(val stream: ResolvedStream, val at: Long)

    private val cache = LruCache<String, Cached>(64)
    private val locks = HashMap<String, Mutex>()
    private val mapLock = Any()

    @Volatile
    private var initialized = false

    fun init() {
        if (!initialized) {
            NewPipe.init(HttpDownloader())
            initialized = true
        }
    }

    /** Buang URL cache untuk videoId (dipakai saat URL lama ditolak server). */
    fun invalidate(videoId: String) {
        cache.remove(videoId)
        cache.remove("$videoId:low")
    }

    suspend fun resolve(videoId: String, lowBitrate: Boolean = false): ResolvedStream {
        val cacheKey = if (lowBitrate) "$videoId:low" else videoId
        cache.get(cacheKey)?.let {
            if (System.currentTimeMillis() - it.at < CACHE_TTL_MS) return it.stream
        }
        val mutex = synchronized(mapLock) { locks.getOrPut(cacheKey) { Mutex() } }
        return mutex.withLock {
            cache.get(cacheKey)?.let {
                if (System.currentTimeMillis() - it.at < CACHE_TTL_MS) return@withLock it.stream
            }
            val stream = withContext(Dispatchers.IO) {
                try {
                    extract(videoId, lowBitrate)
                } catch (error: LinkageError) {
                    // Missing Java/library APIs on older Android must surface as a
                    // playback error, including during prefetch and offline caching.
                    android.util.Log.e("StreamResolver", "Stream extractor incompatible with device", error)
                    throw IllegalStateException(
                        "${error.javaClass.simpleName}: ${error.message?.takeIf { it.isNotBlank() } ?: "API extractor tidak tersedia"}",
                        error,
                    )
                }
            }
            cache.put(cacheKey, Cached(stream, System.currentTimeMillis()))
            stream
        }
    }

    private fun extract(videoId: String, lowBitrate: Boolean = false): ResolvedStream {
        val service = NewPipe.getService(ServiceList.YouTube.getServiceId())
        val extractor = service.getStreamExtractor("https://www.youtube.com/watch?v=$videoId")
        extractor.fetchPage()
        val audio: List<AudioStream> = extractor.audioStreams
        val chosen = if (lowBitrate) {
            audio.filter { it.averageBitrate in 48..110 }.minByOrNull { it.averageBitrate }
                ?: audio.minByOrNull { it.averageBitrate }
                ?: audio.firstOrNull()
        } else {
            audio.maxByOrNull { it.averageBitrate }
        } ?: throw IllegalStateException("Tidak ada stream audio untuk $videoId")
        return ResolvedStream(
            url = chosen.content,
            mimeType = chosen.format?.mimeType ?: "audio/mp4",
            bitrate = chosen.averageBitrate,
            durationSec = extractor.length.toInt(),
        )
    }

    /** Downloader HttpURLConnection untuk NewPipeExtractor (tanpa OkHttp). */
    private class HttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val conn = URL(request.url()).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = request.httpMethod()
                conn.connectTimeout = 30_000
                conn.readTimeout = 60_000
                conn.instanceFollowRedirects = true
                request.headers()?.forEach { (name, values) ->
                    values.forEach { conn.addRequestProperty(name, it) }
                }
                val data = request.dataToSend()
                if (data != null && data.isNotEmpty()) {
                    conn.doOutput = true
                    conn.outputStream.use { it.write(data) }
                }
                val code = conn.responseCode
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val body = stream?.use { input ->
                    val bos = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        bos.write(buf, 0, n)
                    }
                    bos.toString("UTF-8")
                } ?: ""
                val headers = HashMap<String, List<String>>()
                conn.headerFields?.forEach { (k, v) -> if (k != null) headers[k] = v }
                return Response(code, conn.responseMessage ?: "", headers, body, conn.url.toString())
            } finally {
                conn.disconnect()
            }
        }
    }
}
