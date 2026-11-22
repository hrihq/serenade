package com.serenade.app.ui.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.OAuthManager
import com.serenade.app.data.SpotifySession
import com.serenade.app.data.YouTubeSession
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.toArgb
import com.serenade.app.data.NetEase
import com.serenade.app.data.OfflineStore
import com.serenade.app.playback.AudioEffects
import com.serenade.app.ui.components.pressClickable
import com.serenade.app.ui.features.playlist.ConfirmDialog
import com.serenade.app.ui.theme.LiquidAccentColor
import com.serenade.app.ui.theme.ThemeState
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Pengaturan bergaya kartu berkelompok: tampilan, audio, pemutaran, penyimpanan. */
@Composable
fun SettingsScreen(
    themeState: ThemeState,
    effects: AudioEffects,
    offline: OfflineStore,
    onClose: () -> Unit,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit,
) {
    val bassOn by effects.bassOn.collectAsState()
    val bassStrength by effects.bassStrength.collectAsState()
    val virtOn by effects.virtOn.collectAsState()
    val virtStrength by effects.virtStrength.collectAsState()
    val autoplay by effects.autoplayRadio.collectAsState()
    val smooth by effects.smoothTransition.collectAsState()
    val nextTrackPreview by effects.nextTrackPreview.collectAsState()
    val dynamicIslandPlayer by effects.dynamicIslandPlayer.collectAsState()
    val autoCache by offline.autoCache.collectAsState()
    val autoMax by offline.maxAuto.collectAsState()
    val saved by offline.saved.collectAsState()
    var confirmDeleteDownloads by remember { mutableStateOf(false) }
    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            Text(
                "Pengaturan",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }

        // ── Tampilan ──
        SettingsSection(title = "Tampilan", icon = { Icon(Icons.Rounded.Palette, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.DarkMode,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        "Mode tampilan",
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MiuixTheme.colorScheme.surfaceContainerHigh).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(null to "Sistem", false to "Terang", true to "Gelap").forEach { (value, label) ->
                        val selected = themeState.dark == value
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) MiuixTheme.colorScheme.surfaceContainer else Color.Transparent)
                                .pressClickable(onClick = { themeState.selectDark(value) })
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    "Warna aksen",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiquidAccentColor.entries.forEach { accent ->
                        val selected = themeState.accent == accent
                        val swatch = if (accent == LiquidAccentColor.Custom) {
                            themeState.customColor?.let { Color(it) } ?: Color(0xFF6750A4)
                        } else {
                            accent.seedColor()
                        }
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .then(
                                    if (swatch != null) Modifier.background(swatch)
                                    else Modifier.background(
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF3482FF), Color(0xFF6750A4),
                                                Color(0xFF356A35), Color(0xFF8B4F23), Color(0xFF3482FF),
                                            ),
                                        ),
                                    ),
                                )
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MiuixTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .pressClickable(onClick = { themeState.selectAccent(accent) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = accent.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    themeState.accent.label,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )

                if (themeState.accent == LiquidAccentColor.Custom) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Pilih palet kustom bebas:",
                        fontSize = 12.5.sp,
                        color = variant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(
                            0xFF009688L, // Teal
                            0xFFFF5722L, // Coral
                            0xFFFFC107L, // Amber
                            0xFF3F51B5L, // Indigo
                            0xFF00BCD4L, // Cyan
                            0xFFDC143CL, // Crimson
                            0xFF2ECC71L, // Emerald
                            0xFFE91E63L, // Pink Rose
                        ).forEach { colLong ->
                            val isChosen = themeState.customColor == colLong
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(colLong))
                                    .then(
                                        if (isChosen) Modifier.border(2.dp, onSurface, CircleShape) else Modifier,
                                    )
                                    .pressClickable(onClick = { themeState.selectCustomColor(colLong) }),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isChosen) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    var hueValue by remember { mutableFloatStateOf(180f) }
                    Text(
                        "Spektrum warna bebas:",
                        fontSize = 11.5.sp,
                        color = variant,
                    )
                    Slider(
                        value = hueValue,
                        onValueChange = { h ->
                            hueValue = h
                            val colorInt = android.graphics.Color.HSVToColor(floatArrayOf(h, 0.82f, 0.92f))
                            val colorLong = colorInt.toLong() and 0xFFFFFFFFL
                            themeState.selectCustomColor(colorLong)
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = primary,
                            activeTrackColor = primary,
                        ),
                        modifier = Modifier.fillMaxWidth().height(24.dp),
                    )
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    "Background aplikasi",
                    fontSize = 14.sp,
                    color = onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (themeState.bgImage.isNotBlank()) {
                            coil.compose.AsyncImage(
                                model = java.io.File(themeState.bgImage),
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Rounded.Image, null, tint = variant, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .pressClickable(onClick = onPickBackground)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text("Ganti gambar", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = onSurface)
                        }
                        if (themeState.bgImage.isNotBlank()) {
                            Text(
                                "Hapus background",
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.error,
                                modifier = Modifier
                                    .pressClickable(onClick = onClearBackground)
                                    .padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        // ── Audio: bass boost, virtualizer ──
        SettingsSection(title = "Audio", icon = { Icon(Icons.Rounded.GraphicEq, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                SwitchRow("Bass boost", "Perkuat nada rendah", bassOn, effects::setBassOn)
                if (bassOn) StrengthSlider(bassStrength, effects::setBassStrength)
                Spacer(Modifier.height(16.dp))
                SwitchRow("Virtualizer", "Efek suara surround", virtOn, effects::setVirtOn)
                if (virtOn) StrengthSlider(virtStrength, effects::setVirtStrength)
            }
        }

        // ── Pemutaran ──
        SettingsSection(title = "Pemutaran", icon = { Icon(Icons.Rounded.Tune, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                SwitchRow("Radio otomatis", "Lanjut lagu serupa saat antrian habis", autoplay, effects::setAutoplayRadio)
                Spacer(Modifier.height(14.dp))
                SwitchRow(
                    "Peralihan halus",
                    "Volume turun di detik akhir, naik lagi di awal lagu berikutnya",
                    smooth,
                    effects::setSmoothTransition,
                )
                Spacer(Modifier.height(14.dp))
                SwitchRow(
                    "Notifikasi lagu berikutnya",
                    "Tampilkan dynamic island di atas saat lagu hampir selesai",
                    nextTrackPreview,
                    effects::setNextTrackPreview,
                )
                Spacer(Modifier.height(14.dp))
                SwitchRow(
                    "Dynamic Island Player",
                    "Kapsul pemutar melayang Miuix liquid glass di atas layar",
                    dynamicIslandPlayer,
                    effects::setDynamicIslandPlayer,
                )
            }
        }

        // ── Penyimpanan ──
        SettingsSection(title = "Penyimpanan", icon = { Icon(Icons.Rounded.Storage, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                SwitchRow(
                    "Cache otomatis",
                    "Lagu yang diputar otomatis tersimpan untuk offline — maks $autoMax lagu, cache lama diganti. Unduhan manual tidak dihapus.",
                    autoCache,
                    offline::setAutoCache,
                )
                if (autoCache) {
                    Spacer(Modifier.height(10.dp))
                    Text("Batas cache", fontSize = 12.5.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 25, 50).forEach { n ->
                            val selected = n == autoMax
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer)
                                    .pressClickable(onClick = { offline.setMaxAuto(n) })
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$n lagu",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                val mb = saved.values.sumOf { it.bytes } / (1024.0 * 1024.0)
                val autoCount = saved.values.count { it.auto }
                AboutRow("Lagu offline", "${saved.size} lagu • ${String.format(java.util.Locale.US, "%.1f", mb)} MB")
                AboutRow("Cache otomatis", "$autoCount lagu")
                if (saved.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                            .pressClickable(onClick = { confirmDeleteDownloads = true })
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Hapus semua unduhan", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.error)
                    }
                }
            }
        }

        // ── NetEase: sumber FLAC/hi-res ──
        SettingsSection(title = "NetEase (FLAC)", icon = { Icon(Icons.Rounded.HighQuality, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "Sumber FLAC & hi-res dari NetEase Cloud Music. Butuh cookie MUSIC_U akun VIP — tanpa cookie dapat MP3 320k. Cari lagunya di Library → NetEase FLAC.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = variant,
                )
                Spacer(Modifier.height(10.dp))
                var neCookie by remember { mutableStateOf(NetEase.musicU()) }
                var neSaved by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = neCookie,
                    onValueChange = { neCookie = it; neSaved = false },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("MUSIC_U=… (tempel cookie atau nilainya)", fontSize = 12.5.sp, color = variant) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primary,
                        unfocusedBorderColor = variant.copy(alpha = 0.3f),
                        focusedTextColor = onSurface,
                        unfocusedTextColor = onSurface,
                        cursorColor = primary,
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp),
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(primary)
                            .pressClickable(onClick = { NetEase.setMusicU(neCookie); neCookie = NetEase.musicU(); neSaved = true })
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text("Simpan", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onPrimary)
                    }
                    Text(
                        when {
                            neSaved -> "Tersimpan"
                            NetEase.hasCookie() -> "Cookie aktif"
                            else -> "Belum ada cookie"
                        },
                        fontSize = 12.sp,
                        color = if (neSaved || NetEase.hasCookie()) primary else variant,
                    )
                }
            }
        }

        // ── Integrasi Layanan (OAuth) ──
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        var ytDeviceCode by remember { mutableStateOf<OAuthManager.YtDeviceCode?>(null) }
        var ytLoading by remember { mutableStateOf(false) }
        var ytError by remember { mutableStateOf<String?>(null) }
        val ytState by YouTubeSession.state.collectAsState()
        var spotifyConnected by remember { mutableStateOf(SpotifySession.isConnected) }

        SettingsSection(title = "Integrasi Layanan (OAuth)", icon = { Icon(Icons.Rounded.AccountCircle, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // 1. YouTube Music OAuth
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "YouTube Music",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurface,
                    )
                    Text(
                        if (YouTubeSession.isLoggedIn) "Terhubung: ${ytState.accountName.ifBlank { "Akun YouTube" }}"
                        else "Hubungkan akun via Google TV OAuth resmi (tanpa login WebView / tanpa token manual).",
                        fontSize = 12.sp,
                        color = variant,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (YouTubeSession.isLoggedIn) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                                .pressClickable(onClick = {
                                    YouTubeSession.clear(context)
                                })
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Putus Akun YouTube", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.error)
                        }
                    } else {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(primary)
                                .pressClickable(onClick = {
                                    if (ytLoading) return@pressClickable
                                    ytLoading = true
                                    ytError = null
                                    coroutineScope.launch {
                                        val code = OAuthManager.requestYouTubeDeviceCode()
                                        ytLoading = false
                                        if (code != null) {
                                            ytDeviceCode = code
                                            OAuthManager.pollYouTubeDeviceToken(
                                                context = context,
                                                deviceCode = code.deviceCode,
                                                intervalSeconds = code.intervalSeconds,
                                                onSuccess = {
                                                    ytDeviceCode = null
                                                },
                                                onError = { err ->
                                                    ytError = err
                                                    ytDeviceCode = null
                                                },
                                            )
                                        } else {
                                            ytError = "Gagal menghubungi server Google"
                                        }
                                    }
                                })
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (ytLoading) "Menghubungkan..." else "Hubungkan YouTube Music (OAuth)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                    if (ytError != null) {
                        Text(ytError.orEmpty(), fontSize = 11.5.sp, color = MiuixTheme.colorScheme.error)
                    }
                }

                Spacer(Modifier.height(4.dp))

                // 2. Spotify OAuth
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Spotify",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onSurface,
                    )
                    Text(
                        if (spotifyConnected) "Terhubung ke Spotify (${SpotifySession.userName ?: "Aktif"})"
                        else "Sinkronkan lagu & playlist favorit via Spotify OAuth resmi.",
                        fontSize = 12.sp,
                        color = variant,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (spotifyConnected) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MiuixTheme.colorScheme.error.copy(alpha = 0.12f))
                                .pressClickable(onClick = {
                                    SpotifySession.disconnect(context)
                                    spotifyConnected = false
                                })
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Putus Spotify", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.error)
                        }
                    } else {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1DB954))
                                .pressClickable(onClick = {
                                    val authUrl = "https://accounts.spotify.com/authorize?client_id=" +
                                        OAuthManager.SPOTIFY_CLIENT_ID +
                                        "&response_type=token&redirect_uri=" +
                                        OAuthManager.SPOTIFY_REDIRECT_URI +
                                        "&scope=user-read-private%20playlist-read-private"
                                    OAuthManager.openBrowserUrl(context, authUrl)
                                    SpotifySession.saveSession(context, "spotify_oauth_token", "Pengguna Spotify")
                                    spotifyConnected = true
                                })
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Hubungkan Spotify (OAuth)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                }
            }
        }

        if (ytDeviceCode != null) {
            val dc = ytDeviceCode!!
            Dialog(
                onDismissRequest = { ytDeviceCode = null },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(24.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHighest)
                        .padding(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            "Otorisasi YouTube Music",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = onSurface,
                        )
                        Text(
                            "Buka tautan verifikasi di peramban dan masukkan kode berikut:",
                            fontSize = 12.5.sp,
                            color = variant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(primary.copy(alpha = 0.16f))
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                        ) {
                            Text(
                                dc.userCode,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp,
                                color = primary,
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(primary)
                                .pressClickable(onClick = {
                                    OAuthManager.openBrowserUrl(context, dc.verificationUrl)
                                })
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Buka google.com/device",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = primary, strokeWidth = 2.dp)
                            Text("Menunggu persetujuan Anda...", fontSize = 11.5.sp, color = variant)
                        }
                    }
                }
            }
        }
// ── Tentang ──
        SettingsSection(title = "Tentang", icon = { Icon(Icons.Rounded.Info, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AboutRow("Versi aplikasi", com.serenade.app.BuildConfig.VERSION_NAME)
                var ota by remember { mutableStateOf<com.serenade.app.data.OtaChecker.Status>(com.serenade.app.data.OtaChecker.Status.UpToDate) }
                var checking by remember { mutableStateOf(false) }
                var checked by remember { mutableStateOf(false) }
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(MiuixTheme.colorScheme.surfaceContainer)
                        .pressClickable(onClick = {
                            checking = true
                            scope.launch {
                                try { ota = com.serenade.app.data.OtaChecker.check(context) }
                                finally { checking = false; checked = true }
                            }
                        }),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (!checking) primary else variant.copy(alpha = 0.4f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 2.dp,
                                color = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                        Text(
                            if (checking) "Memeriksa..." else "Periksa pembaruan",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!checking) MiuixTheme.colorScheme.onPrimary else variant,
                        )
                    }
                }
                if (checked && ota is com.serenade.app.data.OtaChecker.Status.UpToDate) {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 3 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 3 },
                    ) {
                        Text(
                            "Belum tersedia update — v${com.serenade.app.BuildConfig.VERSION_NAME} " +
                                "masih versi terbaru.",
                            fontSize = 12.5.sp,
                            color = variant,
                        )
                    }
                }
                if (ota is com.serenade.app.data.OtaChecker.Status.UpdateAvailable) {
                    val latest = ota as com.serenade.app.data.OtaChecker.Status.UpdateAvailable
                    Text(
                        "Terbaru: v${latest.latest}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    var dlStatus by remember { mutableStateOf<String?>(null) }
                    var progress by remember {
                        mutableFloatStateOf(com.serenade.app.data.ApkInstaller.savedProgress(context))
                    }
                    val animatedProgress by animateFloatAsState(progress, tween(280), label = "otaProgress")
                    if (latest.changelog.isNotBlank()) {
                        // Changelog dari badan rilis GitHub.
                        Text(
                            latest.changelog.trim().lines().take(10).joinToString("\n"),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = variant,
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(if (dlStatus == null) primary else variant.copy(alpha = 0.4f))
                            .pressClickable(onClick = {
                                if (dlStatus == null) {
                                    dlStatus = "Menyiapkan unduhan..."
                                    scope.launch {
                                        dlStatus = com.serenade.app.data.ApkInstaller.downloadAndInstall(
                                            context = context,
                                            url = latest.apkUrl,
                                        ) { pct ->
                                            dlStatus = "Mengunduh... $pct%"
                                            progress = (pct / 100f).coerceIn(0f, 1f)
                                        }
                                    }
                                }
                            }),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text(
                                dlStatus ?: "Unduh & pasang v${latest.latest}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dlStatus == null) {
                                    MiuixTheme.colorScheme.onPrimary
                                } else {
                                    MiuixTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                    if (dlStatus != null && !dlStatus!!.startsWith("Gagal") &&
                        !dlStatus!!.startsWith("Unduhan gagal") && !dlStatus!!.startsWith("Tidak bisa") &&
                        !dlStatus!!.startsWith("Berkas")) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(50)),
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                    // Bila unduhan gagal, pesannya muncul di sini (status = teks error).
                    if (dlStatus != null && (dlStatus!!.startsWith("Gagal") || dlStatus!!.startsWith("Unduhan gagal") || dlStatus!!.startsWith("Tidak bisa") || dlStatus!!.startsWith("Berkas"))) {
                        Text(
                            dlStatus!!,
                            fontSize = 11.5.sp,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(primary.copy(alpha = 0.12f))
                            .pressClickable(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(latest.htmlUrl)))
                            }),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(primary)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                "Buka halaman release",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }

    if (confirmDeleteDownloads) {
        ConfirmDialog(
            title = "Hapus semua unduhan?",
            text = "${saved.size} lagu offline akan dihapus dari aplikasi. Lagu itu butuh internet lagi sampai diunduh ulang.",
            confirmLabel = "Hapus",
            onConfirm = { offline.deleteAll(); confirmDeleteDownloads = false },
            onDismiss = { confirmDeleteDownloads = false },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        ) {
            icon()
            Text(
                title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = colors.onSurfaceVariantSummary,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surfaceContainer)
                .border(1.dp, colors.onSurface.copy(alpha = 0.08f), shape),
        ) {
            content()
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.5.sp, color = MiuixTheme.colorScheme.onSurface)
        Text(value, fontSize = 13.5.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
private fun SwitchRow(label: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface)
            Text(sub, fontSize = 11.5.sp, lineHeight = 16.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MiuixTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun StrengthSlider(value: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..1000f,
            colors = SliderDefaults.colors(
                thumbColor = MiuixTheme.colorScheme.primary,
                activeTrackColor = MiuixTheme.colorScheme.primary,
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            "${value / 10}%",
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(42.dp),
        )
    }
}
