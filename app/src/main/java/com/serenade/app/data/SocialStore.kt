package com.serenade.app.data

import android.content.Context
import android.os.SystemClock
import android.util.Base64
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
data class ListenTogetherMember(val id: String, val name: String, val host: Boolean)
data class ListenTogetherState(
    val roomCode: String = "",
    val username: String = "",
    val isHost: Boolean = false,
    val hostId: String = "",
    val trackId: String = "",
    val trackTitle: String = "",
    val trackArtist: String = "",
    val positionMs: Long = 0,
    val playing: Boolean = false,
    val updatedAtMs: Long = 0,
    val receivedAtElapsedMs: Long = 0,
    val members: List<ListenTogetherMember> = emptyList(),
    val busy: Boolean = false,
    val error: String? = null,
)
data class SocialState(
    val enabled: Boolean = false, val busy: Boolean = false, val name: String = "",
    val code: String = "", val friends: List<SocialPerson> = emptyList(),
    val leaders: List<SocialPerson> = emptyList(), val search: List<SocialProfile> = emptyList(),
    val hasSearched: Boolean = false, val searching: Boolean = false,
    val error: String? = null,
)

/** Anonymous device account; no service-role credential is ever shipped in the APK. */
class SocialStore(private val context: Context, private val engine: PlaybackEngine) {
    private val prefs = context.getSharedPreferences("serenade_social", Context.MODE_PRIVATE)
    val configured = BuildConfig.SOCIAL_URL.startsWith("https://") && BuildConfig.SOCIAL_KEY.isNotBlank()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private val mutable = MutableStateFlow(SocialState(
        enabled = prefs.getBoolean("enabled", false), name = prefs.getString("name", "").orEmpty(),
    ))
    val state: StateFlow<SocialState> = mutable
    private val togetherMutable = MutableStateFlow(ListenTogetherState(username = prefs.getString("together_name", "").orEmpty()))
    val togetherState: StateFlow<ListenTogetherState> = togetherMutable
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
            var lastTogetherSync = 0L
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                // Only count sound actually played; don't credit suspension or buffering.
                if (engine.isPlaying.value && mutable.value.enabled) elapsedListening += (now - last).coerceIn(0, 1500)
                last = now
                if (configured && mutable.value.enabled &&
                    (engine.isPlaying.value || screenOpen || publishedPlaying) && now - lastSync >= 25_000) {
                    sync()
                    lastSync = SystemClock.elapsedRealtime()
                }
                if (configured && togetherMutable.value.roomCode.isNotBlank() && now - lastTogetherSync >= 2200) {
                    syncListenTogether(engine.currentSong, engine.positionMs.value, engine.isPlaying.value)
                    lastTogetherSync = SystemClock.elapsedRealtime()
                }
                delay(1000)
            }
        }
        scope.launch {
            kotlinx.coroutines.flow.combine(engine.isPlaying, engine.index) { playing, idx -> playing to idx }
                .collect {
                    if (configured && mutable.value.enabled) {
                        sync()
                    }
                }
        }
    }

    fun setScreenOpen(open: Boolean) {
        screenOpen = open
        if (open && mutable.value.enabled) refresh()
        if (!open) searchProfiles("")
    }
    fun refresh() { scope.launch { sync() } }

    suspend fun createListenTogetherRoom(username: String): Boolean = lock.withLock {
        val name = username.trim()
        if (!configured) {
            togetherMutable.value = togetherMutable.value.copy(error = "Layanan Listen Together belum dikonfigurasi.")
            return@withLock false
        }
        if (name.length !in 2..32) {
            togetherMutable.value = togetherMutable.value.copy(error = "Username harus 2–32 karakter.")
            return@withLock false
        }
        togetherMutable.value = togetherMutable.value.copy(busy = true, error = null)
        try {
            val result = rpc("listen_room_create", JSONObject().put("username", name)) as JSONObject
            val code = result.getString("room_code").uppercase()
            prefs.edit().putString("together_name", name).apply()
            togetherMutable.value = ListenTogetherState(roomCode = code, username = name, isHost = true)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            togetherMutable.value = togetherMutable.value.copy(busy = false, error = e.message ?: "Room gagal dibuat.")
            false
        }
    }

    suspend fun joinListenTogetherRoom(username: String, roomCode: String): Boolean = lock.withLock {
        val name = username.trim()
        val code = roomCode.trim().uppercase()
        if (!configured) {
            togetherMutable.value = togetherMutable.value.copy(error = "Layanan Listen Together belum dikonfigurasi.")
            return@withLock false
        }
        if (name.length !in 2..32 || code.length != 6) {
            togetherMutable.value = togetherMutable.value.copy(error = "Periksa username dan room code.")
            return@withLock false
        }
        togetherMutable.value = togetherMutable.value.copy(busy = true, error = null)
        try {
            val result = rpc("listen_room_join", JSONObject().put("username", name).put("room_code", code)) as JSONObject
            val canonical = result.getString("room_code").uppercase()
            val hostId = result.optString("host_id")
            prefs.edit().putString("together_name", name).apply()
            togetherMutable.value = ListenTogetherState(
                roomCode = canonical,
                username = name,
                isHost = hostId.isNotBlank() && hostId == accessUserId(),
                hostId = hostId,
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            togetherMutable.value = togetherMutable.value.copy(busy = false, error = e.message ?: "Room tidak ditemukan.")
            false
        }
    }

    suspend fun leaveListenTogetherRoom() = lock.withLock {
        val current = togetherMutable.value
        if (current.roomCode.isNotBlank()) {
            runCatching { rpc("listen_room_leave", JSONObject().put("room_code", current.roomCode)) }
        }
        togetherMutable.value = ListenTogetherState(username = current.username)
    }

    suspend fun inviteFriendToRoom(roomCode: String, friendCode: String): Boolean = withContext(Dispatchers.IO) {
        if (!configured || roomCode.isBlank() || friendCode.isBlank()) return@withContext false
        runCatching {
            rpc("listen_room_invite", JSONObject().put("room_code", roomCode.trim().uppercase()).put("friend_code", friendCode.trim()))
            true
        }.getOrDefault(false)
    }

    suspend fun syncListenTogether(song: Song?, positionMs: Long, playing: Boolean) = lock.withLock {
        val current = togetherMutable.value
        if (!configured || current.roomCode.isBlank()) return@withLock
        try {
            if (current.isHost) {
                val sharedSong = song?.takeIf { it.localUri.isBlank() && !it.videoId.startsWith("ne:") }
                rpc("listen_room_publish", JSONObject()
                    .put("room_code", current.roomCode)
                    .put("track_id", sharedSong?.videoId ?: "")
                    .put("track_title", sharedSong?.title ?: "")
                    .put("track_artist", sharedSong?.artist ?: "")
                    .put("position_ms", positionMs.coerceAtLeast(0))
                    .put("is_playing", playing && sharedSong != null))
            }
            val result = rpc("listen_room_state", JSONObject().put("room_code", current.roomCode)) as JSONObject
            val hostId = result.optString("host_id")
            val membersJson = result.optJSONArray("members") ?: JSONArray()
            val members = (0 until membersJson.length()).map { index ->
                val item = membersJson.getJSONObject(index)
                ListenTogetherMember(item.optString("id"), item.optString("name"), item.optBoolean("host"))
            }
            val isHostUser = current.isHost || (hostId.isNotBlank() && hostId == accessUserId())
            togetherMutable.value = current.copy(
                hostId = hostId,
                isHost = isHostUser,
                trackId = result.optString("track_id"),
                trackTitle = result.optString("track_title"),
                trackArtist = result.optString("track_artist"),
                positionMs = result.optLong("position_ms").coerceAtLeast(0),
                playing = result.optBoolean("playing"),
                updatedAtMs = result.optLong("updated_at_ms"),
                receivedAtElapsedMs = SystemClock.elapsedRealtime(),
                members = members,
                busy = false,
                error = null,
            )
            if (!isHostUser) {
                val tid = result.optString("track_id")
                val ttitle = result.optString("track_title")
                val tartist = result.optString("track_artist")
                val rPlaying = result.optBoolean("playing")
                val rPos = result.optLong("position_ms").coerceAtLeast(0)
                if (tid.isNotBlank()) {
                    val remoteSong = Song(tid, ttitle, tartist)
                    if (engine.currentSong?.videoId != tid) {
                        engine.playSong(remoteSong)
                    }
                    if (!engine.resolving.value) {
                        val elapsed = if (rPlaying) (SystemClock.elapsedRealtime() - togetherMutable.value.receivedAtElapsedMs).coerceAtLeast(0) else 0L
                        val targetPos = rPos + elapsed
                        if (kotlin.math.abs(engine.positionMs.value - targetPos) > 3000) {
                            engine.seekTo(targetPos)
                        }
                        if (engine.isPlaying.value != rPlaying) {
                            engine.setPlaying(rPlaying)
                        }
                    }
                } else if (engine.isPlaying.value) {
                    engine.setPlaying(false)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            togetherMutable.value = current.copy(busy = false, error = e.message ?: "Sinkronisasi room gagal.")
        }
    }

    private fun accessUserId(): String {
        prefs.getString("user_id", "")?.takeIf(String::isNotBlank)?.let { return it }
        val payload = access.split('.').getOrNull(1) ?: return ""
        return runCatching {
            val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            JSONObject(String(Base64.decode(payload, flags), Charsets.UTF_8)).optString("sub")
        }.getOrDefault("")
    }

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
                    val msg = e.message.orEmpty()
                    val userFriendly = if (msg.contains("409")) null else msg
                    mutable.value = mutable.value.copy(error = userFriendly, searching = false)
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
        if (!configured || mutable.value.busy) return
        val savedName = prefs.getString("name", "").orEmpty().trim()
        if (savedName.isBlank()) {
            mutable.value = mutable.value.copy(error = "Isi dan simpan nama profil Anda terlebih dahulu.")
            return
        }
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
            var result = runCatching { rpc("social_heartbeat", payload) as JSONObject }.getOrNull()
            if (result == null) {
                val savedName = prefs.getString("name", "").orEmpty()
                if (savedName.isNotBlank()) {
                    runCatching {
                        rpc("social_profile", JSONObject().put("display_name", savedName).put("sharing", true))
                        result = rpc("social_heartbeat", payload) as JSONObject
                    }
                }
            }
            if (result == null) {
                result = rpc("social_heartbeat", payload) as JSONObject
            }
            val finalResult = result!!
            elapsedListening = (elapsedListening - credited).coerceAtLeast(0)
            mutable.value = mutable.value.copy(code = finalResult.getString("code"), error = null)
            publishedPlaying = engine.isPlaying.value
            val feed = runCatching { rpc("social_feed", JSONObject()) as? JSONObject }.getOrNull()
            if (feed != null) {
                checkFollowers(feed.optJSONArray("followers"))
                mutable.value = mutable.value.copy(
                    friends = people(feed.optJSONArray("friends") ?: JSONArray()),
                    leaders = people(feed.optJSONArray("leaders") ?: JSONArray()),
                )
            }
            val invites = runCatching { rpc("listen_room_check_invites", JSONObject()) as? JSONArray }.getOrNull()
            if (invites != null) {
                for (i in 0 until invites.length()) {
                    val inv = invites.getJSONObject(i)
                    val roomCode = inv.optString("room_code")
                    val fromName = inv.optString("from_name")
                    if (roomCode.isNotBlank() && roomCode != togetherMutable.value.roomCode) {
                        SocialNotifier.notifyInviteTogether(context, fromName, roomCode)
                    }
                }
            }
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { mutable.value = mutable.value.copy(error = e.message) }
    }

    private fun checkFollowers(followersArray: JSONArray?) {
        if (followersArray == null) return
        val currentCodes = mutableSetOf<String>()
        val currentFollowers = mutableListOf<Pair<String, String>>()
        for (i in 0 until followersArray.length()) {
            val item = followersArray.optJSONObject(i) ?: continue
            val code = item.optString("code")
            val name = item.optString("name")
            if (code.isNotBlank()) {
                currentCodes.add(code)
                currentFollowers.add(code to name)
            }
        }
        val hasInitialized = prefs.contains("known_followers")
        val knownCodes = prefs.getStringSet("known_followers", emptySet()).orEmpty()
        if (hasInitialized) {
            for ((code, name) in currentFollowers) {
                if (code !in knownCodes) {
                    SocialNotifier.notifyNewFollower(context, name)
                }
            }
        }
        prefs.edit().putStringSet("known_followers", currentCodes).apply()
    }

    private fun people(array: JSONArray): List<SocialPerson> = (0 until array.length()).map { i ->
        val p = array.getJSONObject(i)
        val id = p.optString("track_id")
        SocialPerson(p.getString("code"), p.getString("name"),
            if (id.isBlank()) null else Song(id, p.optString("track_title"), p.optString("track_artist")), p.optLong("seconds"))
    }

    private suspend fun rpc(name: String, body: JSONObject): Any = withContext(Dispatchers.IO) {
        suspend fun authenticate(forceSignup: Boolean = false): JSONObject {
            val refresh = prefs.getString("refresh", "").orEmpty()
            return if (!forceSignup && refresh.isNotBlank()) {
                try {
                    request("/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refresh), "") as JSONObject
                } catch (_: Exception) {
                    prefs.edit().remove("access").remove("refresh").remove("user_id").remove("expires").apply()
                    access = ""
                    expiresAt = 0
                    request("/auth/v1/signup", JSONObject(), "") as JSONObject
                }
            } else {
                prefs.edit().remove("access").remove("refresh").remove("user_id").remove("expires").apply()
                access = ""
                expiresAt = 0
                request("/auth/v1/signup", JSONObject(), "") as JSONObject
            }
        }

        if (access.isBlank() || System.currentTimeMillis() >= expiresAt - 60_000) {
            val session = authenticate()
            access = session.getString("access_token")
            expiresAt = System.currentTimeMillis() + session.getLong("expires_in") * 1000
            prefs.edit().putString("access", access).putString("refresh", session.getString("refresh_token"))
                .putString("user_id", session.optJSONObject("user")?.optString("id")
                    ?.takeIf { !it.isNullOrBlank() } ?: prefs.getString("user_id", ""))
                .putLong("expires", expiresAt).apply()
        }
        try {
            request("/rest/v1/rpc/$name", body, access)
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("401")) {
                val newSession = authenticate(forceSignup = true)
                access = newSession.getString("access_token")
                expiresAt = System.currentTimeMillis() + newSession.getLong("expires_in") * 1000
                prefs.edit().putString("access", access).putString("refresh", newSession.getString("refresh_token"))
                    .putString("user_id", newSession.optJSONObject("user")?.optString("id")
                        ?.takeIf { !it.isNullOrBlank() } ?: "")
                    .putLong("expires", expiresAt).apply()

                val savedName = prefs.getString("name", "").orEmpty()
                if (savedName.isNotBlank() && name != "social_profile") {
                    runCatching {
                        request("/rest/v1/rpc/social_profile", JSONObject().put("display_name", savedName).put("sharing", mutable.value.enabled), access)
                    }
                }
                request("/rest/v1/rpc/$name", body, access)
            } else {
                throw e
            }
        }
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
                serverMessage == "PROFILE_REQUIRED" -> "Simpan nama di profil terlebih dahulu sebelum mengikuti teman."
                serverMessage == "Sharing disabled" -> "Berbagi musik belum aktif. Simpan profil kembali untuk mengaktifkan."
                serverMessage == "LISTEN_NAME_INVALID" -> "Username harus 2–32 karakter."
                serverMessage == "LISTEN_ROOM_FULL" -> "Room sudah penuh. Maksimal 20 pendengar."
                serverMessage == "LISTEN_ROOM_NOT_FOUND" -> "Room code tidak ditemukan atau sudah kedaluwarsa."
                serverMessage == "LISTEN_ROOM_NOT_MEMBER" -> "Akun ini bukan peserta room tersebut."
                serverMessage == "LISTEN_ROOM_NOT_HOST" -> "Hanya host yang dapat mengirim status pemutaran."
                serverMessage.contains("ambiguous", ignoreCase = true) ->
                    "Fungsi room di server ambigu. Jalankan backend/migrations/003_listen_together.sql terbaru."
                status == 404 && path.contains("/rpc/listen_room_") ->
                    "Fitur Listen Together belum aktif di server. Jalankan backend/migrations/003_listen_together.sql."
                status == 404 && path.contains("/rpc/social_find_profiles") ->
                    "Pencarian nama belum aktif di server. Jalankan backend/migrations/001_social_find_profiles.sql di Supabase SQL Editor."
                status == 404 -> "Endpoint layanan tidak ditemukan (HTTP 404). Periksa URL Supabase yang dipakai build aplikasi."
                status == 401 -> "Sesi kedaluwarsa (HTTP 401). Memperbarui sesi…"
                status == 409 && serverMessage.contains("name_claims", ignoreCase = true) ->
                    "Nama sudah digunakan. Silakan pilih nama lain."
                status == 409 -> "Gagal memproses data server (HTTP 409). Pastikan migrasi SQL 007 telah diterapkan di Supabase."
                status == 429 -> "Terlalu banyak permintaan. Coba lagi nanti."
                else -> "Aktivitas belum tersinkron (HTTP $status). Periksa koneksi dan pengaturan layanan."
            })
            return if (text.startsWith("{")) JSONObject(text) else JSONObject()
        } finally { conn.disconnect() }
    }
}
