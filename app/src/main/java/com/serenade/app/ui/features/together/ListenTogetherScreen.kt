package com.serenade.app.ui.features.together

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.serenade.app.data.SocialStore
import com.serenade.app.playback.PlaybackEngine
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class OrbitState { IDLE, CONNECTING, LIVE, ERROR }

internal data class OrbitMember(val initial: String, val color: Color, val isHost: Boolean)

internal const val ROOM_CODE_LENGTH = 6

internal fun sanitizeRoomCode(raw: String): String =
    raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(ROOM_CODE_LENGTH)

@Composable
fun ListenTogetherScreen(
    store: SocialStore,
    engine: PlaybackEngine,
    onClose: () -> Unit,
    onSettings: () -> Unit,
) {
    val state by store.togetherState.collectAsState()
    val socialState by store.state.collectAsState()
    val isPlaying by engine.isPlaying.collectAsState()
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var username by rememberSaveable { mutableStateOf(state.username.ifBlank { store.state.value.name }) }
    var roomCode by rememberSaveable { mutableStateOf(state.roomCode) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showInviteDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Listen Together", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    if (state.roomCode.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        LivePill(if (state.playing) "LIVE" else "PAUSE", colors.primary)
                    }
                }
                Text("Dengarkan lagu yang sama bersama teman", fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Pengaturan", tint = colors.onSurface) }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Tutup", tint = colors.onSurface) }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val inRoom = state.roomCode.isNotBlank()
            val artworkUrl = if (inRoom) {
                if (state.trackId.isNotBlank()) "https://i.ytimg.com/vi/${state.trackId}/hqdefault.jpg"
                else engine.currentSong?.thumbnail.orEmpty()
            } else engine.currentSong?.thumbnail.orEmpty()

            val orbitState = when {
                state.busy -> OrbitState.CONNECTING
                (localError ?: state.error) != null -> OrbitState.ERROR
                inRoom -> OrbitState.LIVE
                else -> OrbitState.IDLE
            }

            val orbitMembers = remember(state.members) {
                state.members.mapIndexed { idx, member ->
                    val color = if (member.host) colors.primary else when (idx % 4) {
                        0 -> Color(0xFF64B5F6)
                        1 -> Color(0xFF81C784)
                        2 -> Color(0xFFFFB74D)
                        else -> Color(0xFFBA68C8)
                    }
                    OrbitMember(
                        initial = member.name.trim().take(1).uppercase().ifEmpty { "?" },
                        color = color,
                        isHost = member.host
                    )
                }
            }

            TogetherOrbit(
                artworkUrl = artworkUrl,
                contentDescription = if (inRoom) state.trackTitle else engine.currentSong?.title,
                state = orbitState,
                isPlaying = if (inRoom) state.playing else isPlaying,
                accent = colors.primary,
                trackColor = colors.surfaceContainerHigh,
                members = orbitMembers,
                size = 200.dp,
            )

            if (!inRoom) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (engine.currentSong != null) "Siap dibagikan" else "Belum ada lagu diputar",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    engine.currentSong?.let {
                        Text(
                            "${it.title} · ${it.artist}",
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, null, tint = colors.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Profil Pendengar", fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.take(32); localError = null },
                            label = { Text("Nama pengguna") },
                            supportingText = { Text("2–32 karakter") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Groups, null, tint = colors.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Gabung Ruang", fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                        Text(
                            "Ketik 6 digit room code dari temanmu:",
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariantSummary,
                        )
                        RoomCodeBoxes(
                            code = roomCode,
                            accent = colors.primary,
                            foreground = colors.onSurface,
                            card = colors.surfaceContainer,
                            onCodeChange = { roomCode = it; localError = null },
                            onComplete = { clean ->
                                if (username.trim().length in 2..32 && !state.busy) {
                                    scope.launch { localError = null; store.joinListenTogetherRoom(username, clean) }
                                }
                            },
                            enabled = !state.busy,
                        )
                        OutlinedButton(
                            onClick = {
                                scope.launch { localError = null; store.joinListenTogetherRoom(username, roomCode) }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            enabled = !state.busy && username.trim().length in 2..32 && roomCode.trim().length == 6,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text("Gabung ruang")
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Radio, null, tint = colors.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Buat Ruang Baru", fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                        Text(
                            "Jadilah host dan putar lagu untuk didengarkan bersama teman.",
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariantSummary,
                        )
                        Button(
                            onClick = {
                                scope.launch { localError = null; store.createListenTogetherRoom(username) }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            enabled = !state.busy && username.trim().length in 2..32,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            if (state.busy) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.onPrimary)
                            } else {
                                Icon(Icons.Rounded.Radio, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Buat ruang sekarang")
                            }
                        }
                    }
                }

                if (!store.configured) {
                    Text("Layanan Listen Together belum dikonfigurasi di build ini.", color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        state.trackTitle.ifBlank { "Menunggu host memutar lagu" },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    state.trackArtist.takeIf(String::isNotBlank)?.let {
                        Text(it, fontSize = 13.sp, color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TogetherStatusTile(
                        label = "Peran",
                        value = if (state.isHost) "Host" else "Tamu",
                        icon = if (state.isHost) Icons.Rounded.Radio else Icons.Rounded.Person,
                        emphasis = if (state.isHost) colors.primary else null,
                        foreground = colors.onSurface,
                        card = colors.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    )
                    TogetherStatusTile(
                        label = "Pendengar",
                        value = "${state.members.size} orang",
                        icon = Icons.Rounded.Groups,
                        emphasis = null,
                        foreground = colors.onSurface,
                        card = colors.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    )
                    TogetherStatusTile(
                        label = "Status",
                        value = if (state.playing) "Live" else "Tersinkron",
                        icon = Icons.Rounded.Check,
                        emphasis = if (state.playing) colors.primary else null,
                        foreground = colors.onSurface,
                        card = colors.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Kode Ruang", color = colors.onSurfaceVariantSummary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        RoomCodeBoxes(
                            code = state.roomCode,
                            accent = colors.primary,
                            foreground = colors.onSurface,
                            card = colors.surfaceContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Room Code", state.roomCode))
                                    Toast.makeText(context, "Kode ruang disalin: ${state.roomCode}", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Salin Kode")
                            }
                            Button(
                                onClick = { showInviteDialog = true },
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Undang")
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Pendengar di Ruang (${state.members.size})", fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 16.sp)
                        state.members.sortedByDescending { it.host }.forEachIndexed { idx, member ->
                            val avatarColor = if (member.host) colors.primary else when (idx % 4) {
                                0 -> Color(0xFF64B5F6)
                                1 -> Color(0xFF81C784)
                                2 -> Color(0xFFFFB74D)
                                else -> Color(0xFFBA68C8)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape).background(avatarColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        member.name.trim().take(1).uppercase().ifEmpty { "?" },
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(member.name, color = colors.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (member.host) "Host Ruang" else "Mendengarkan bersama",
                                        fontSize = 12.sp,
                                        color = colors.onSurfaceVariantSummary,
                                    )
                                }
                                if (member.host) {
                                    Box(
                                        Modifier.clip(CircleShape).background(colors.primary.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        Text("HOST", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isHost && engine.currentSong?.let { it.localUri.isNotBlank() || it.videoId.startsWith("ne:") } == true) {
                    Text("Catatan: Room hanya membagikan lagu YouTube yang dapat diputar semua peserta.", color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = { scope.launch { store.leaveListenTogetherRoom() } },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                ) {
                    Icon(Icons.Rounded.ExitToApp, null, Modifier.size(18.dp), tint = colors.error)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isHost) "Tutup ruang" else "Keluar dari ruang", fontWeight = FontWeight.Bold)
                }
            }

            (localError ?: state.error)?.let {
                Text(it, color = colors.error, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(10.dp))
        }

        if (showInviteDialog && state.roomCode.isNotBlank()) {
            InviteFriendsDialog(
                roomCode = state.roomCode,
                friends = socialState.friends,
                onDismiss = { showInviteDialog = false },
                onInviteFriend = { friend ->
                    scope.launch {
                        val ok = store.inviteFriendToRoom(state.roomCode, friend.id)
                        if (ok) {
                            Toast.makeText(context, "Ajakan terkirim ke ${friend.name}!", Toast.LENGTH_SHORT).show()
                        } else {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Hai ${friend.name}! Yuk dengarkan musik bareng di Serenade. Gabung room: https://serenade.app/together?room=${state.roomCode}")
                            }
                            context.startActivity(Intent.createChooser(send, "Kirim Ajakan ke ${friend.name}").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        }
                    }
                },
                onShareLink = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Dengarkan lagu bareng aku di Serenade! Gabung room: https://serenade.app/together?room=${state.roomCode}")
                    }
                    context.startActivity(Intent.createChooser(send, "Undang ke Ruang").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                },
            )
        }
    }
}

@Composable
internal fun TogetherOrbit(
    artworkUrl: String?,
    contentDescription: String?,
    state: OrbitState,
    isPlaying: Boolean,
    accent: Color,
    trackColor: Color,
    members: List<OrbitMember> = emptyList(),
    size: Dp = 200.dp,
    modifier: Modifier = Modifier,
) {
    val errorColor = MaterialTheme.colorScheme.error
    val ringColor by animateColorAsState(
        if (state == OrbitState.ERROR) errorColor else accent, tween(400), label = "orbitRingColor"
    )
    val infinite = rememberInfiniteTransition(label = "orbit")
    val sweepRotation = infinite.animateFloat(
        0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "orbitSweep"
    )
    val liveRotation = infinite.animateFloat(
        0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "orbitLive"
    )
    val breathe = infinite.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "orbitBreathe"
    )
    val memberSpin = infinite.animateFloat(
        0f, 360f, infiniteRepeatable(tween(48_000, easing = LinearEasing)), label = "orbitMembers"
    )
    val fill by animateFloatAsState(
        when (state) {
            OrbitState.IDLE -> 0.28f
            OrbitState.CONNECTING -> 0.30f
            OrbitState.LIVE, OrbitState.ERROR -> 1f
        },
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "orbitFill"
    )
    val artPulse = infinite.animateFloat(
        0.985f, 1.015f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "orbitArt"
    )
    val pulsing = state == OrbitState.LIVE && isPlaying

    val ringWidth = size * 0.065f
    val artInset = size * 0.15f
    val bubble = size * 0.155f

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = ringWidth.toPx()
            val inset = stroke / 2f + bubble.toPx() * 0.18f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            when (state) {
                OrbitState.CONNECTING -> rotate(sweepRotation.value) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(ringColor.copy(alpha = 0f), ringColor, ringColor)),
                        startAngle = 0f, sweepAngle = 360f * fill, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                OrbitState.IDLE -> rotate(-90f) {
                    drawArc(
                        ringColor.copy(alpha = breathe.value), 0f, 360f * fill, false, topLeft, arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                OrbitState.LIVE -> rotate(if (isPlaying) liveRotation.value else 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(ringColor, ringColor.copy(alpha = 0.45f), ringColor.copy(alpha = 0.85f), ringColor)
                        ),
                        startAngle = 0f, sweepAngle = 360f * fill, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                OrbitState.ERROR -> drawArc(ringColor, -90f, 360f * fill, false, topLeft, arcSize, style = Stroke(stroke))
            }
        }

        Box(
            Modifier
                .padding(artInset)
                .fillMaxSize()
                .graphicsLayer {
                    val s = if (pulsing) artPulse.value else 1f
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(trackColor),
            contentAlignment = Alignment.Center
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Rounded.Groups, null, tint = accent, modifier = Modifier.size(size * 0.25f))
            }
        }

        val shown = members.take(8)
        if (shown.isNotEmpty()) {
            val spinning = state == OrbitState.LIVE && isPlaying
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val radiusPx = (constraints.maxWidth / 2f) - with(LocalDensity.current) {
                    (ringWidth * 0.5f + bubble * 0.18f).toPx()
                }
                val bubblePx = with(LocalDensity.current) { bubble.toPx() }
                val width = constraints.maxWidth / 2f
                val height = constraints.maxHeight / 2f
                shown.forEachIndexed { index, member ->
                    Box(
                        Modifier
                            .offset {
                                val spin = if (spinning) memberSpin.value else 0f
                                val angle = Math.toRadians((-90.0 + spin + index * 360.0 / shown.size))
                                val cx = width + radiusPx * cos(angle).toFloat()
                                val cy = height + radiusPx * sin(angle).toFloat()
                                IntOffset((cx - bubblePx / 2).roundToInt(), (cy - bubblePx / 2).roundToInt())
                            }
                            .size(bubble)
                            .clip(CircleShape)
                            .background(member.color)
                            .border(if (member.isHost) 2.dp else 1.dp, if (member.isHost) accent else Color.White.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            member.initial,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = (bubble.value * 0.42f).sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TogetherStatusTile(
    label: String,
    value: String,
    icon: ImageVector,
    emphasis: Color?,
    foreground: Color,
    card: Color,
    modifier: Modifier = Modifier,
) {
    val container by animateColorAsState(emphasis?.copy(alpha = 0.16f) ?: card, tween(300), label = "tileBg")
    val valueColor by animateColorAsState(emphasis ?: foreground, tween(300), label = "tileFg")
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(icon, null, tint = valueColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, color = foreground.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
        Text(
            value,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RoomCodeBoxes(
    code: String,
    accent: Color,
    foreground: Color,
    card: Color,
    modifier: Modifier = Modifier,
    onCodeChange: ((String) -> Unit)? = null,
    onComplete: (String) -> Unit = {},
    enabled: Boolean = true,
) {
    val editable = onCodeChange != null
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }

    Box(modifier.fillMaxWidth()) {
        if (editable) {
            BasicTextField(
                value = TextFieldValue(code, TextRange(code.length)),
                onValueChange = { value ->
                    val clean = sanitizeRoomCode(value.text)
                    if (clean != code) {
                        onCodeChange?.invoke(clean)
                        if (clean.length == ROOM_CODE_LENGTH) {
                            keyboard?.hide()
                            onComplete(clean)
                        }
                    }
                },
                enabled = enabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { if (code.length >= 4) onComplete(code) }),
                textStyle = TextStyle(color = Color.Transparent),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent),
                modifier = Modifier
                    .matchParentSize()
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (editable) Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = enabled,
                    ) {
                        focus.requestFocus()
                        keyboard?.show()
                    } else Modifier
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(ROOM_CODE_LENGTH) { index ->
                val char = code.getOrNull(index)
                val active = editable && focused && (index == code.length || (index == ROOM_CODE_LENGTH - 1 && code.length == ROOM_CODE_LENGTH))
                val border by animateColorAsState(
                    when {
                        active -> accent
                        char != null -> accent.copy(alpha = 0.55f)
                        else -> foreground.copy(alpha = 0.22f)
                    },
                    tween(180), label = "codeBoxBorder"
                )
                val pop by animateFloatAsState(
                    if (char != null) 1f else 0.94f,
                    spring(dampingRatio = 0.45f, stiffness = 700f), label = "codeBoxPop"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(0.82f)
                        .scale(pop)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                char != null -> accent.copy(alpha = 0.16f)
                                active -> accent.copy(alpha = 0.08f)
                                else -> foreground.copy(alpha = 0.06f)
                            }
                        )
                        .border(1.5.dp, border, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (char != null) {
                        Text(
                            text = char.toString(),
                            color = foreground,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(foreground.copy(alpha = if (active) 0.5f else 0.22f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LivePill(text: String, color: Color) {
    val infinite = rememberInfiniteTransition(label = "livePill")
    val dot = infinite.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "liveDot"
    )
    Row(
        Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .graphicsLayer { alpha = dot.value }
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun InviteFriendsDialog(
    roomCode: String,
    friends: List<com.serenade.app.data.SocialPerson>,
    onDismiss: () -> Unit,
    onInviteFriend: (com.serenade.app.data.SocialPerson) -> Unit,
    onShareLink: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp)),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
                shape = RoundedCornerShape(28.dp),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Ajak Teman", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                            Text("Dengarkan lagu bersama di room $roomCode", fontSize = 12.sp, color = colors.onSurfaceVariantSummary)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, null, tint = colors.onSurface)
                        }
                    }

                    if (friends.isNotEmpty()) {
                        Text(
                            "Teman Terhubung (${friends.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            friends.take(6).forEach { friend ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceContainerHigh)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        Modifier.size(34.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            friend.name.take(1).uppercase(),
                                            color = colors.primary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(friend.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1)
                                        Text(friend.song?.title ?: "Sedang offline", fontSize = 11.5.sp, color = colors.onSurfaceVariantSummary, maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onInviteFriend(friend) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Ajak", fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            "Belum ada teman yang saling mengikuti di Serenade.\nKamu bisa membagikan link room ke WhatsApp atau Telegram:",
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }

                    Button(
                        onClick = onShareLink,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bagikan Link Room", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
