package com.serenade.app.ui.features.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.serenade.app.data.SocialStore
import com.serenade.app.data.Song
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SocialScreen(store: SocialStore, onClose: () -> Unit, onPlay: (Song) -> Unit) {
    val state by store.state.collectAsState()
    var name by remember { mutableStateOf(state.name) }
    var code by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    DisposableEffect(store) {
        store.setScreenOpen(true)
        onDispose { store.setScreenOpen(false) }
    }
    Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)
        .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onClose) { Text("Kembali") }
        Text("Friend Activity", style = MaterialTheme.typography.headlineMedium, color = MiuixTheme.colorScheme.onSurface)
        if (!store.configured) {
            Text("Layanan komunitas belum aktif. Fitur teman dan ranking akan tersedia setelah layanan Serenade diaktifkan.", color = MiuixTheme.colorScheme.onSurface)
            return@Column
        }
        Text("Bagikan lagu yang sedang diputar dan ikut ranking mingguan. Lagu lokal tidak dibagikan. Akun ini tersimpan di perangkat; hapus data aplikasi akan membuat identitas baru.", color = MiuixTheme.colorScheme.onSurface)
        OutlinedTextField(value = name, onValueChange = { name = it.take(32) }, label = { Text("Nama tampilan") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { store.save(name, !state.enabled) }, enabled = !state.busy && name.trim().length >= 2) {
            Text(if (state.enabled) "Matikan berbagi aktivitas" else "Aktifkan berbagi aktivitas")
        }
        if (state.enabled) {
            TextButton(onClick = { store.save(name, true) }, enabled = !state.busy) { Text("Simpan nama") }
            if (state.code.isNotBlank()) {
                Text("Kode teman: ${state.code}", color = MiuixTheme.colorScheme.onSurface)
                TextButton(onClick = { clipboard.setText(AnnotatedString(state.code)) }) { Text("Salin kode saya") }
            }
            OutlinedTextField(value = code, onValueChange = { code = it.take(36) }, label = { Text("Kode teman") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { store.follow(code) }, enabled = !state.busy && code.trim().length == 36) { Text("Ikuti teman") }
            TextButton(onClick = store::refresh, enabled = !state.busy) { Text("Segarkan") }
            Text("Sedang didengarkan teman", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
            Text("Diperbarui sekitar 15 detik. Aktivitas kedaluwarsa otomatis saat teman offline.", color = MiuixTheme.colorScheme.onSurface)
            if (state.friends.isEmpty()) Text("Belum mengikuti teman. Minta kode teman lalu tambahkan di atas.", color = MiuixTheme.colorScheme.onSurface)
            state.friends.forEach { friend ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(friend.name, style = MaterialTheme.typography.titleMedium)
                        val song = friend.song
                        Text(if (song == null) "Tidak membagikan lagu saat ini" else "${song.title} · ${song.artist}")
                        if (song != null) TextButton(onClick = { onPlay(song) }) { Text("Putar lagu ini") }
                        TextButton(onClick = { store.follow(friend.id, remove = true) }, enabled = !state.busy) { Text("Berhenti mengikuti") }
                    }
                }
            }
            Text("Top pendengar minggu ini", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
            Text("Peringkat berdasarkan menit dengar sejak Senin 00.00 UTC saat berbagi aktif dan online.", color = MiuixTheme.colorScheme.onSurface)
            if (state.leaders.isEmpty()) Text("Belum ada pendengar di ranking minggu ini.", color = MiuixTheme.colorScheme.onSurface)
            state.leaders.forEachIndexed { i, person ->
                Text("${i + 1}. ${person.name} · ${person.seconds / 60} menit", color = MiuixTheme.colorScheme.onSurface)
            }
        }
        if (state.busy) CircularProgressIndicator()
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
