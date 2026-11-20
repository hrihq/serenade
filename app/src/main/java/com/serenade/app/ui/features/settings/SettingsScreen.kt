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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val eqOn by effects.eqOn.collectAsState()
    val eqPreset by effects.eqPreset.collectAsState()
    val eqBands by effects.eqBands.collectAsState()
    val eqInfo by effects.eqInfo.collectAsState()
    val bassOn by effects.bassOn.collectAsState()
    val bassStrength by effects.bassStrength.collectAsState()
    val virtOn by effects.virtOn.collectAsState()
    val virtStrength by effects.virtStrength.collectAsState()
    val autoplay by effects.autoplayRadio.collectAsState()
    val smooth by effects.smoothTransition.collectAsState()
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
                        val swatch = accent.seedColor()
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

        // ── Audio: equalizer, bass boost, virtualizer ──
        SettingsSection(title = "Audio", icon = { Icon(Icons.Rounded.GraphicEq, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
            Column(Modifier.padding(16.dp)) {
                SwitchRow("Equalizer", "Atur nada per frekuensi", eqOn, effects::setEqOn)
                if (eqOn) {
                    val info = eqInfo
                    if (info == null) {
                        Text(
                            "Equalizer tidak tersedia di perangkat ini.",
                            fontSize = 12.sp,
                            color = variant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    } else {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PresetChip("Custom", eqPreset == -1) { effects.setEqPreset(-1) }
                            info.presetNames.forEachIndexed { i, name ->
                                PresetChip(name, eqPreset == i) { effects.setEqPreset(i) }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        info.bandFreqsHz.forEachIndexed { b, hz ->
                            val level = eqBands.getOrElse(b) { 0 }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (hz >= 1000) "${hz / 1000}kHz" else "${hz}Hz",
                                    fontSize = 11.5.sp,
                                    color = variant,
                                    modifier = Modifier.width(46.dp),
                                )
                                Slider(
                                    value = level.toFloat(),
                                    onValueChange = { effects.setBand(b, it.toInt()) },
                                    valueRange = info.minLevel.toFloat()..info.maxLevel.toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
                                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                                )
                                Text(
                                    "${if (level >= 0) "+" else ""}${level / 100}dB",
                                    fontSize = 11.5.sp,
                                    color = variant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(44.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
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

        // ── YouTube Music (opsional) ──
        val context = LocalContext.current
                SettingsSection(title = "YouTube Music", icon = { Icon(Icons.Rounded.HighQuality, null, tint = primary, modifier = Modifier.size(18.dp)) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Hubungkan akun YouTube Music untuk musik video / stream dari YouTube tanpa login Google.",
                            fontSize = 12.5.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        var ytToken by remember { mutableStateOf("") }
                        var ytSaved by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = ytToken,
                            onValueChange = { ytToken = it; ytSaved = false },
                            label = { Text("Token akses YouTube Music") },
                            placeholder = { Text("Paste token dari music.youtube.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (!ytSaved) primary else variant.copy(alpha = 0.4f))
                                    .pressClickable(onClick = {
                                        val token = ytToken.trim().removePrefix("Bearer").trim()
                                        if (token.isNotEmpty()) {
                                            com.serenade.app.data.YouTubeSession.saveTokens(context, token, null)
                                            ytSaved = true
                                        }
                                    })
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Simpan", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (!ytSaved) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface)
                            }
                            if (ytSaved) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(MiuixTheme.colorScheme.surfaceContainer)
                                        .pressClickable(onClick = {
                                            com.serenade.app.data.YouTubeSession.clear(context)
                                            ytToken = ""
                                            ytSaved = false
                                        })
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("Putus", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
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
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        ) {
            icon()
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer),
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

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MiuixTheme.colorScheme.surfaceContainerHigh,
            )
            .pressClickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}