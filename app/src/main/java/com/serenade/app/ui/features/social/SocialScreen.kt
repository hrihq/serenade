package com.serenade.app.ui.features.social

import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.SocialPerson
import com.serenade.app.data.SocialProfile
import com.serenade.app.data.SocialStore
import com.serenade.app.data.Song
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

@Composable
fun SocialScreen(store: SocialStore, onClose: () -> Unit, onPlay: (Song) -> Unit) {
    val state by store.state.collectAsState()
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("serenade_social", android.content.Context.MODE_PRIVATE) }
    var name by remember { mutableStateOf(state.name) }
    var friendName by remember { mutableStateOf("") }
    var selectedProfile by remember { mutableStateOf<SocialProfile?>(null) }
    var avatarPath by remember { mutableStateOf(prefs.getString("avatar_path", "").orEmpty()) }
    var bannerPath by remember { mutableStateOf(prefs.getString("banner_path", "").orEmpty()) }
    var pickingBanner by remember { mutableStateOf(false) }
    val profileImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runCatching {
            val dir = File(context.filesDir, "social-profile").apply { mkdirs() }
            val file = File(dir, if (pickingBanner) "banner.jpg" else "avatar.jpg")
            context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use(input::copyTo) }
            if (pickingBanner) { bannerPath = file.absolutePath; prefs.edit().putString("banner_path", bannerPath).apply() }
            else { avatarPath = file.absolutePath; prefs.edit().putString("avatar_path", avatarPath).apply() }
        }
    }
    DisposableEffect(store) {
        store.setScreenOpen(true)
        onDispose { store.setScreenOpen(false) }
    }
    Column(
        Modifier.fillMaxSize().background(MiuixTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onClose) {
            Icon(Icons.Rounded.ArrowBack, null)
            Spacer(Modifier.width(6.dp))
            Text("Kembali")
        }
        Text("Teman", style = MaterialTheme.typography.headlineMedium, color = MiuixTheme.colorScheme.onSurface)
        if (!store.configured) {
            Text("Layanan komunitas belum aktif. Fitur teman dan ranking akan tersedia setelah layanan Serenade diaktifkan.", color = MiuixTheme.colorScheme.onSurface)
            return@Column
        }
        if (state.enabled) Leaderboard(state.leaders)
        Text("Bagikan aktivitas musik secara opsional. Profil dan nama Anda terlihat oleh teman yang mengikuti Anda; lagu lokal tetap pribadi.", color = MiuixTheme.colorScheme.onSurface)
        OutlinedTextField(value = name, onValueChange = { name = it.take(32) }, label = { Text("Nama tampilan") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = { store.save(name, !state.enabled) }, enabled = !state.busy && name.trim().length >= 2) {
            Text(if (state.enabled) "Matikan berbagi aktivitas" else "Aktifkan berbagi aktivitas")
        }
        if (state.enabled) {
            TextButton(onClick = { store.save(name, true) }, enabled = !state.busy && name.trim().length >= 2 && name.trim() != state.name) {
                Text("Simpan profil")
            }
            ProfileCard(state.name, avatarPath, bannerPath,
                onAvatar = { pickingBanner = false; profileImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onBanner = { pickingBanner = true; profileImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
            Text("Cari teman", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
            Text("Masukkan nama tampilan teman, pilih profil yang cocok, lalu ikuti.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = friendName,
                    onValueChange = { friendName = it.take(32); store.searchProfiles(friendName) },
                    label = { Text("Nama teman") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
            if (state.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.search.forEach { profile ->
                Card(onClick = { selectedProfile = profile }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        InitialAvatar(profile.name, Color(0xFF94B6A0))
                        Spacer(Modifier.width(12.dp))
                        Text(profile.name, Modifier.weight(1f), color = MiuixTheme.colorScheme.onSurface)
                        Text("Lihat profil", color = MiuixTheme.colorScheme.primary)
                    }
                }
            }
            if (state.hasSearched && state.search.isEmpty()) {
                Text("Profil tidak ditemukan. Pastikan nama benar dan teman mengaktifkan berbagi.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            Text("Sedang didengarkan teman", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
            Text("Diperbarui otomatis setiap 3 menit. Aktivitas kedaluwarsa saat teman offline.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            if (state.friends.isEmpty()) Text("Belum mengikuti teman. Cari nama teman di atas untuk mulai.", color = MiuixTheme.colorScheme.onSurface)
            state.friends.forEach { friend ->
                Card(onClick = { selectedProfile = SocialProfile(friend.id, friend.name) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InitialAvatar(friend.name, MiuixTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(friend.name, style = MaterialTheme.typography.titleMedium, color = MiuixTheme.colorScheme.onSurface)
                        }
                        val song = friend.song
                        Text(if (song == null) "Tidak membagikan lagu saat ini" else "${song.title} · ${song.artist}", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            TextButton(onClick = store::refresh, enabled = !state.busy) { Text("Segarkan") }
        }
        if (state.busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp))
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    selectedProfile?.let { profile ->
        val followed = state.friends.firstOrNull { it.id == profile.id }
        AlertDialog(
            onDismissRequest = { selectedProfile = null },
            icon = { InitialAvatar(profile.name, MiuixTheme.colorScheme.primary, 52.dp) },
            title = { Text(followed?.name ?: profile.name) },
            text = {
                val song = followed?.song
                if (song != null) {
                    Column {
                        Text("${song.title} · ${song.artist}")
                        TextButton(onClick = { onPlay(song); selectedProfile = null }) { Text("Putar lagu") }
                    }
                } else if (followed != null) Text("Tidak membagikan lagu saat ini")
            },
            confirmButton = {
                TextButton(enabled = !state.busy, onClick = {
                    store.follow(profile.id, remove = followed != null)
                    selectedProfile = null
                    if (followed == null) friendName = ""
                }) { Text(if (followed == null) "Ikuti" else "Berhenti mengikuti") }
            },
            dismissButton = { TextButton(onClick = { selectedProfile = null }) { Text("Tutup") } },
        )
    }
}

@Composable
private fun ProfileCard(name: String, avatar: String, banner: String, onAvatar: () -> Unit, onBanner: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
        Column {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(MiuixTheme.colorScheme.primaryContainer)) {
                if (banner.isNotBlank()) coil.compose.AsyncImage(banner, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                TextButton(onClick = onBanner, modifier = Modifier.align(Alignment.TopEnd)) { Text("Ganti banner") }
            }
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(Modifier.size(54.dp).clip(CircleShape).background(MiuixTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
                    if (avatar.isNotBlank()) coil.compose.AsyncImage(avatar, null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    else InitialAvatar(name, MiuixTheme.colorScheme.primary, 50.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PROFIL ANDA", style = MaterialTheme.typography.labelLarge, color = MiuixTheme.colorScheme.primary)
                    Text(name, style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
                    Text("Bisa ditemukan lewat nama", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                androidx.compose.material3.IconButton(onClick = onAvatar) { Icon(Icons.Rounded.Edit, "Ganti foto profil") }
            }
        }
    }
}

@Composable
private fun Leaderboard(leaders: List<SocialPerson>) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Star, null, tint = MiuixTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Top pendengar", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
                    Text("Minggu ini · reset Senin", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                Text("MINGGUAN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
            }
            if (leaders.isEmpty()) {
                Text("Belum ada pendengar di ranking minggu ini.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else {
                val podiumOrder = listOf(1, 0, 2).filter { it < leaders.size }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    podiumOrder.forEach { index ->
                        val person = leaders[index]
                        val rank = index + 1
                        val accent = when (rank) {
                            1 -> Color(0xFFE0B64F)
                            2 -> Color(0xFF9BA9B8)
                            else -> Color(0xFFC9815C)
                        }
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(19.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 7.dp, vertical = if (rank == 1) 14.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("#$rank", color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            InitialAvatar(person.name, accent, if (rank == 1) 42.dp else 36.dp)
                            Text(person.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurface)
                            Text("${person.seconds / 60} mnt", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                }
                leaders.drop(3).take(7).forEachIndexed { offset, person ->
                    val rank = offset + 4
                    val maxSeconds = leaders.first().seconds.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("$rank", Modifier.width(24.dp), fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            InitialAvatar(person.name, MiuixTheme.colorScheme.primary, 30.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(person.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurface)
                            Text("${person.seconds / 60}m", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        LinearProgressIndicator(
                            progress = { (person.seconds.toFloat() / maxSeconds).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(start = 34.dp),
                            color = MiuixTheme.colorScheme.primary,
                            trackColor = MiuixTheme.colorScheme.surfaceContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InitialAvatar(name: String, color: Color, size: androidx.compose.ui.unit.Dp = 38.dp) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?", fontWeight = FontWeight.Bold, color = color)
    }
}
