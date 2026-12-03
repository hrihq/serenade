package com.serenade.app.ui.features.social

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.infiniteRepeatable
import androidx.compose.animation.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.tileMode
import androidx.compose.ui.graphics.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.SocialPerson
import com.serenade.app.data.SocialProfile
import com.serenade.app.data.SocialStore
import com.serenade.app.data.Song
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

private val AuroraGradient = Brush.verticalGradient(
    listOf(
        Color(0xFF6366F9),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFFF472B6),
        Color(0xFFF87171),
        Color(0xFFFB923C),
        Color(0xFFEAB308),
        Color(0xFF84CC16),
    ),
    tileMode = androidx.compose.foundation.layout.tileMode.Repeat,
)

@Composable
fun SocialScreen(store: SocialStore, topPadding: Dp = 0.dp, onPlay: (Song) -> Unit) {
    val state by store.state.collectAsState()
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("serenade_social", android.content.Context.MODE_PRIVATE) }
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("home") }
    var name by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(state.name) }
    var friendName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var followingOnly by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var selectedProfile by remember { mutableStateOf<SocialProfile?>(null) }
    var avatarPath by remember { mutableStateOf(prefs.getString("avatar_path", "").orEmpty()) }
    var bannerPath by remember { mutableStateOf(prefs.getString("banner_path", "").orEmpty()) }
    var pickingBanner by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf<String?>(null) }
    val profileImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runCatching {
            val dir = File(context.filesDir, "social-profile").apply { mkdirs() }
            val file = File(dir, "${if (pickingBanner) "banner" else "avatar"}-${System.currentTimeMillis()}.jpg")
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input -> file.outputStream().use(input::copyTo) }
            val previous = if (pickingBanner) bannerPath else avatarPath
            if (pickingBanner) bannerPath = file.absolutePath else avatarPath = file.absolutePath
            prefs.edit().putString(if (pickingBanner) "banner_path" else "avatar_path", file.absolutePath).apply()
            previous.takeIf { it.isNotBlank() }?.let { File(it).delete() }
            imageError = null
        }.onFailure { imageError = "Foto tidak dapat disimpan. Coba pilih lagi." }
    }
    DisposableEffect(store) {
        store.setScreenOpen(true)
        onDispose { store.setScreenOpen(false) }
    }
    LaunchedEffect(saving, state.busy, state.name, state.error) {
        if (saving && !state.busy) {
            if (state.error == null && state.name == name.trim()) { page = "profile"; saving = false }
            else if (state.error != null) saving = false
        }
    }
    androidx.activity.compose.BackHandler(enabled = page != "home" && selectedProfile == null) {
        page = if (page == "edit") "profile" else "home"
    }
    val primary = MiuixTheme.colorScheme.primary
    Column(
        modifier = Modifier.fillMaxSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(
                primary.copy(alpha = 0.08f),
                MiuixTheme.colorScheme.background,
            )),
        ).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = topPadding + 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (page != "home") androidx.compose.material3.IconButton(onClick = { page = if (page == "edit") "profile" else "home" }) {
                Icon(Icons.Rounded.ArrowBack, "Kembali", tint = primary)
            }
            Text(when (page) { "search" -> "Cari Teman"; "profile" -> "Profil Saya"; "edit" -> "Edit Profil"; else -> "Teman" },
                Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            if (page == "home") TextButton(onClick = { page = "profile" }) { Text("Profil saya") }
            if (page == "edit") Button(onClick = { saving = true; store.save(name, state.enabled) },
                enabled = store.configured && !state.busy && name.trim().length in 2..32) { Text("Simpan") }
        }
        if (!store.configured) Text("Layanan Teman belum aktif.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        when (page) {
            "home" -> {
                Text("Nikmati musik bersama teman-temanmu", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                if (!state.enabled) {
                    SocialPanel {
                        Text("Mulai terhubung", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
                        Text("Pilih nama unik dan aktifkan berbagi di profil untuk menemukan teman dan masuk ranking.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Button(onClick = { page = "profile" }) { Text("Atur profil") }
                    }
                }
                Leaderboard(state.leaders)
                Text("Cari Teman", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Card(onClick = { page = "search" }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = primary.copy(alpha = 0.10f))) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Cari nama teman...", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Sedang didengarkan teman", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                    TextButton(onClick = store::refresh, enabled = state.enabled && !state.busy) { Text("Segarkan") }
                }
                if (state.friends.isEmpty()) SocialPanel {
                    Text("Musik lebih seru bersama teman", fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                    Text("Cari dan ikuti teman untuk melihat lagu yang mereka bagikan di sini.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                state.friends.forEach { friend ->
                    Card(onClick = { selectedProfile = SocialProfile(friend.id, friend.name) }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            InitialAvatar(friend.name, primary, 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(friend.name, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                                Text(friend.song?.title ?: "Sedang tidak membagikan musik", maxLines = 1, overflow = TextOverflow.Ellipsis, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                friend.song?.let { Text(it.artist, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
                            }
                            friend.song?.let { song -> TextButton(onClick = { onPlay(song) }) { Text("Putar") } }
                        }
                    }
                }
            }
            "search" -> {
                OutlinedTextField(value = friendName, onValueChange = { friendName = it.take(32); store.searchProfiles(friendName) },
                    placeholder = { Text("Cari nama teman...") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(28.dp), enabled = state.enabled)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.FilterChip(selected = !followingOnly, onClick = { followingOnly = false }, label = { Text("Semua") })
                    androidx.compose.material3.FilterChip(selected = followingOnly, onClick = { followingOnly = true }, label = { Text("Mengikuti") })
                }
                if (!state.enabled) Text("Aktifkan berbagi aktivitas di profil untuk mencari teman.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                val results = if (followingOnly) state.friends.filter { it.name.contains(friendName.trim(), ignoreCase = true) }.map { SocialProfile(it.id, it.name) } else state.search
                results.forEach { profile ->
                    val followed = state.friends.any { it.id == profile.id }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { selectedProfile = profile }, modifier = Modifier.weight(1f)) {
                            InitialAvatar(profile.name, primary, 48.dp)
                            Spacer(Modifier.width(14.dp))
                            Text(profile.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                        }
                        androidx.compose.material3.FilledTonalButton(onClick = { store.follow(profile.id, remove = followed) }, enabled = !state.busy) {
                            Text(if (followed) "Mengikuti" else "Ikuti")
                        }
                    }
                }
                if (!state.searching && results.isEmpty()) SocialPanel {
                    Icon(Icons.Rounded.Search, null, Modifier.size(54.dp), tint = primary)
                    Text(if (state.hasSearched || followingOnly) "Tidak ada hasil ditemukan" else "Temukan teman musikmu", fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                    Text(if (state.hasSearched) "Coba kata kunci lain!" else "Masukkan minimal 2 karakter nama.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            "profile", "edit" -> {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
                    Column {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(150.dp).background(primary.copy(alpha = 0.18f))) {
                            if (bannerPath.isNotBlank()) coil.compose.AsyncImage(bannerPath, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            TextButton(onClick = { pickingBanner = true; profileImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.align(Alignment.TopEnd)) { Text("Ganti banner") }
                        }
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.foundation.layout.Box(Modifier.size(84.dp).clip(CircleShape).background(primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                    if (avatarPath.isNotBlank()) coil.compose.AsyncImage(avatarPath, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else InitialAvatar(state.name, primary, 80.dp)
                                }
                                TextButton(onClick = { pickingBanner = false; profileImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Ganti foto") }
                            }
                            if (page == "edit") {
                                OutlinedTextField(value = name, onValueChange = { name = it.take(32) }, label = { Text("Nama tampilan unik") },
                                    isError = state.error?.startsWith("Nama ") == true,
                                    supportingText = { Text(state.error?.takeIf { it.startsWith("Nama ") } ?: "${name.length} / 32 · Nama tidak boleh sama dengan pengguna lain") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                            } else {
                                Text(state.name.ifBlank { "Profil Anda" }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                                Text(if (state.enabled) "Berbagi aktivitas musik aktif" else "Aktivitas musik pribadi", color = primary)
                                Text("${state.friends.size} Mengikuti", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                Button(onClick = { name = state.name; page = "edit" }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Edit, null); Spacer(Modifier.width(8.dp)); Text("Edit Profil") }
                            }
                        }
                    }
                }
                if (page == "profile") {
                    SocialPanel {
                        Text("Profil ini dapat ditemukan melalui nama saat berbagi aktif.", color = MiuixTheme.colorScheme.onSurface)
                        Text("Foto dan banner disimpan di perangkat ini.", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    Button(onClick = { if (state.name.isBlank()) { name = state.name; page = "edit" } else store.save(state.name, !state.enabled) },
                        enabled = store.configured && !state.busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.enabled) "Matikan berbagi aktivitas" else "Aktifkan berbagi aktivitas")
                    }
                }
            }
        }
        if (state.busy || state.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        imageError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    selectedProfile?.let { profile ->
        val followed = state.friends.firstOrNull { it.id == profile.id }
        androidx.compose.ui.window.Dialog(onDismissRequest = { selectedProfile = null }) {
            Card(shape = RoundedCornerShape(32.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextButton(onClick = { selectedProfile = null }, modifier = Modifier.align(Alignment.End)) { Text("Tutup") }
                    InitialAvatar(profile.name, primary, 88.dp)
                    Text(profile.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                    Text(if (followed?.song != null) "Sedang mendengarkan musik" else "Teman musik di Serenade", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    followed?.song?.let { song ->
                        Text("${song.title} · ${song.artist}", color = MiuixTheme.colorScheme.onSurface)
                        TextButton(onClick = { onPlay(song); selectedProfile = null }) { Text("Putar lagu") }
                    }
                    Button(onClick = { store.follow(profile.id, remove = followed != null) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (followed == null) "Ikuti" else "Berhenti mengikuti")
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun SocialPanel(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Leaderboard(leaders: List<SocialPerson>) {
    var showAll by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MiuixTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Star, null, tint = MiuixTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Top pendengar", style = MaterialTheme.typography.titleLarge, color = MiuixTheme.colorScheme.onSurface)
                    Text("Total waktu mendengarkan · tanpa reset", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                if (leaders.size > 10) TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Ringkas" else "Lihat semua (${leaders.size})") }
            }
            if (leaders.isEmpty()) {
                Text("Belum ada pendengar di ranking.", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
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
                            Modifier.weight(1f).height(if (rank == 1) 190.dp else 164.dp).clip(RoundedCornerShape(19.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 7.dp, vertical = if (rank == 1) 14.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("#$rank", color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            InitialAvatar(person.name, accent, if (rank == 1) 64.dp else 48.dp)
                            Text(person.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurface)
                            Text("${person.seconds / 60} mnt", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                }
                val remainingLeaders = leaders.drop(3).let { if (showAll) it else it.take(7) }
                remainingLeaders.forEachIndexed { offset, person ->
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