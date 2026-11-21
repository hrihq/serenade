package com.serenade.app.data

import android.content.Context
import android.os.SystemClock
import com.serenade.app.BuildConfig
import com.serenade.app.playback.PlaybackEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class SocialPerson(val id: String, val name: String, val song: Song?, val seconds: Long)
data class SocialProfile(val id: String, val name: String)
data class SocialState(
    val enabled: Boolean = false, val busy: Boolean = false, val name: String = "",
    val code: String = "", val friends: List<SocialPerson> = emptyList(),
    val leaders: List<SocialPerson> = emptyList(), val search: List<SocialProfile> = emptyList(),
    val hasSearched: Boolean = false, val searching: Boolean = false,
    val error: String? = null,
)

/** Anonymous device account; no service-role credential is ever shipped in the APK. */
class SocialStore(context: Context, private val engine: PlaybackEngine) {
    private val prefs = context.getSharedPreferences("serenade_social", Context.MODE_PRIVATE)
    val configured = BuildConfig.SOCIAL_URL.startsWith("https://") && BuildConfig.SOCIAL_KEY.isNotBlank()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private val mutable = MutableStateFlow(SocialState(
        enabled = prefs.getBoolean("enabled", false), name = prefs.getString("name", "").orEmpty(),
    ))
    val state: StateFlow<SocialState> = mutable
    private var expiresAt = prefs.getLong("expires", 0)
    private var access = prefs.getString("access", "").orEmpty()
    private var screenOpen = false
    private var elapsedListening = 0L
    private var publishedPlaying = false
    private var searchJob: Job? = null

    init {
        scope.launch {
            var last = SystemClock.elapsedRealtime()
            var lastSync = 0L
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                // Only count sound actually played; don't credit suspension or buffering.
                if (engine.isPlaying.value && mutable.value.enabled) elapsedListening += (now - last).coerceIn(0, 1500)
                last = now
                if (configured && mutable.value.enabled &&
                    (engine.isPlaying.value || screenOpen || publishedPlaying) && now - lastSync >= 180_000) {
                    sync()
                    lastSync = SystemClock.elapsedRealtime()
                }
                delay(1000)
            }
        }
    }

    fun setScreenOpen(open: Boolean) {
        screenOpen = open
        if (open && mutable.value.enabled) refresh()
        if (!open) searchProfiles("")
    }
    fun refresh() { scope.launch { sync() } }

    fun searchProfiles(name: String) {
        searchJob?.cancel()
        val query = name.trim()
        val valid = configured && mutable.value.enabled && query.length in 2..32
        mutable.value = mutable.value.copy(search = emptyList(), hasSearched = false, searching = valid)
        if (!valid) return
        searchJob = scope.launch {
            delay(350)
            lock.withLock {
                try {
                    val result = rpc("social_find_profiles", JSONObject().put("query", query)) as JSONObject
                    ensureActive()
                    val profiles = result.optJSONArray("profiles") ?: JSONArray()
                    mutable.value = mutable.value.copy(
                        search = (0 until profiles.length()).map { i ->
                            val profile = profiles.getJSONObject(i)
                            SocialProfile(profile.getString("code"), profile.getString("name"))
                        },
                        hasSearched = true, searching = false, error = null,
                    )
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) {
                    mutable.value = mutable.value.copy(error = e.message, searching = false)
                }
            }
        }
    }

    fun save(name: String, enabled: Boolean) {
        if (!configured || mutable.value.busy) return
        scope.launch {
            lock.withLock {
                mutable.value = mutable.value.copy(busy = true, error = null)
                try {
                    require(name.trim().length in 2..32) { "Nama harus 2–32 karakter." }
                    rpc("social_profile", JSONObject().put("display_name", name.trim()).put("sharing", enabled))
                    prefs.edit().putString("name", name.trim()).putBoolean("enabled", enabled).apply()
                    mutable.value = mutable.value.copy(name = name.trim(), enabled = enabled)
                    if (!enabled) {
                        elapsedListening = 0
                        publishedPlaying = false
                        searchProfiles("")
                        mutable.value = mutable.value.copy(friends = emptyList(), leaders = emptyList())
                    }
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message)
                } finally { mutable.value = mutable.value.copy(busy = false) }
            }
            if (enabled && mutable.value.enabled) sync()
        }
    }

    fun follow(code: String, remove: Boolean = false) {
        scope.launch {
            var succeeded = false
            lock.withLock {
                try {
                    mutable.value = mutable.value.copy(busy = true, error = null)
                    rpc("social_follow", JSONObject().put("friend_code", code.trim()).put("remove_friend", remove))
                    succeeded = true
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message)
                } finally { mutable.value = mutable.value.copy(busy = false) }
            }
            if (succeeded) sync()
        }
    }

    private suspend fun sync() = lock.withLock {
        if (!configured || !mutable.value.enabled) return@withLock
        try {
            val credited = elapsedListening
            // Never upload local song metadata or content/file URIs.
            val song = engine.currentSong?.takeIf { engine.isPlaying.value && it.localUri.isBlank() }
            val payload = JSONObject().put("listened_ms", credited)
                .put("track_id", song?.videoId ?: "").put("track_title", song?.title ?: "")
                .put("track_artist", song?.artist ?: "")
            val result = rpc("social_heartbeat", payload) as JSONObject
            elapsedListening = (elapsedListening - credited).coerceAtLeast(0)
            mutable.value = mutable.value.copy(code = result.getString("code"), error = null)
            publishedPlaying = engine.isPlaying.value
            if (screenOpen) {
                val feed = rpc("social_feed", JSONObject()) as JSONObject
                mutable.value = mutable.value.copy(friends = people(feed.getJSONArray("friends")), leaders = people(feed.getJSONArray("leaders")))
            }
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message) }
    }

    private fun people(array: JSONArray): List<SocialPerson> = (0 until array.length()).map { i ->
        val p = array.getJSONObject(i)
        val id = p.optString("track_id")
        SocialPerson(p.getString("code"), p.getString("name"),
            if (id.isBlank()) null else Song(id, p.optString("track_title"), p.optString("track_artist")), p.optLong("seconds"))
    }

    private suspend fun rpc(name: String, body: JSONObject): Any = withContext(Dispatchers.IO) {
        if (access.isBlank() || System.currentTimeMillis() >= expiresAt - 60_000) {
            val refresh = prefs.getString("refresh", "").orEmpty()
            val session = request(
                if (refresh.isBlank()) "/auth/v1/signup" else "/auth/v1/token?grant_type=refresh_token",
                if (refresh.isBlank()) JSONObject() else JSONObject().put("refresh_token", refresh), "",
            ) as JSONObject
            access = session.getString("access_token")
            expiresAt = System.currentTimeMillis() + session.getLong("expires_in") * 1000
            prefs.edit().putString("access", access).putString("refresh", session.getString("refresh_token"))
                .putLong("expires", expiresAt).apply()
        }
        request("/rest/v1/rpc/$name", body, access)
    }

    private fun request(path: String, body: JSONObject, token: String): Any {
        val conn = URL(BuildConfig.SOCIAL_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10_000; conn.readTimeout = 15_000
            conn.setRequestProperty("apikey", BuildConfig.SOCIAL_KEY)
            if (token.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            val text = (if (status < 400) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val serverMessage = runCatching { JSONObject(text).optString("message") }.getOrDefault("")
            if (status >= 400) throw IllegalStateException(when {
                serverMessage == "SOCIAL_NAME_TAKEN" -> "Nama sudah digunakan. Silakan pilih nama lain."
                serverMessage == "SOCIAL_NAME_INVALID" -> "Nama harus 2–32 karakter."
                status == 404 && path.contains("/rpc/social_find_profiles") ->
                    "Pencarian nama belum aktif di server. Jalankan backend/migrations/001_social_find_profiles.sql di Supabase SQL Editor."
                status == 404 -> "Endpoint layanan tidak ditemukan (HTTP 404). Periksa URL Supabase yang dipakai build aplikasi."
                status == 401 -> "Sesi kedaluwarsa. Coba lagi atau periksa konfigurasi layanan."
                status == 429 -> "Terlalu banyak permintaan. Coba lagi nanti."
                else -> "Aktivitas belum tersinkron (HTTP $status). Periksa koneksi dan pengaturan layanan."
            })
            return if (text.startsWith("{")) JSONObject(text) else JSONObject()
        } finally { conn.disconnect() }
    }
}
