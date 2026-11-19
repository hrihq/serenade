package com.serenade.app.ui.features.onboarding

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.serenade.app.data.TvAuth
import com.serenade.app.data.YouTubeSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Login Google RESMI via Authorization API (Play Services):
 * tombol "Lanjut dengan Google" memunculkan bottom sheet pilih akun +
 * persetujuan scope YouTube milik Android/Google sendiri — bukan UI tiruan.
 * Access token yang diterima langsung dipakai InnerTube (Bearer).
 *
 * Syarat: aplikasi terdaftar di Google Cloud Console (OAuth client Android
 * dengan packageName com.serenade.app + SHA-1 keystore). Bila belum, error
 * dijelaskan apa adanya dan jalur kode TV tetap tersedia sebagai cadangan.
 */
@Composable
fun GoogleLoginScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authClient = remember { Identity.getAuthorizationClient(context) }
    val authRequest = remember {
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/youtube")))
            .build()
    }

    var mode by remember { mutableStateOf("google") } // google | tv
    var phase by remember { mutableStateOf("idle") } // idle | loading | code | success | error
    var errorMsg by remember { mutableStateOf("") }

    var handleResultFn: ((AuthorizationResult) -> Unit)? = null

    // Bottom sheet Google (pilih akun / persetujuan) dirender oleh sistem.
    val resolutionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { res ->
        android.util.Log.i("SerenadeAuth", "resolution resultCode=${res.resultCode} hasData=${res.data != null}")
        // Proses hasil bila ada data — apa pun resultCode-nya (sebagian
        // versi Play Services mengirim hasil dengan resultCode non-OK).
        val data = res.data
        if (data != null) {
            try {
                val result = authClient.getAuthorizationResultFromIntent(data)
                handleResultFn?.invoke(result)
                return@rememberLauncherForActivityResult
            } catch (e: Exception) {
                android.util.Log.w("SerenadeAuth", "Gagal parse hasil authorization", e)
            }
        }
        if (res.resultCode == Activity.RESULT_CANCELED) {
            errorMsg = "Login dibatalkan.\n\nJika setelah pilih akun muncul layar " +
                "\"Access blocked\": tambahkan akun Google Anda sebagai test user " +
                "di OAuth consent screen (Google Cloud Console), lalu coba lagi.\n\n" +
                "Alternatif tanpa setup: gunakan kode TV."
            phase = "error"
        } else {
            phase = "idle"
        }
    }

    fun handleResult(result: AuthorizationResult) {
        android.util.Log.i(
            "SerenadeAuth",
            "result hasResolution=${result.hasResolution()} token=${!result.accessToken.isNullOrBlank()}",
        )
        if (result.hasResolution()) {
            resolutionLauncher.launch(
                IntentSenderRequest.Builder(result.pendingIntent!!.intentSender).build(),
            )
            return
        }
        val token = result.accessToken
        if (token.isNullOrBlank()) {
            errorMsg = "Google tidak memberikan token akses."
            phase = "error"
            return
        }
        scope.launch {
            YouTubeSession.saveTokens(context, token, null)
            val acc = runCatching { result.toGoogleSignInAccount() }.getOrNull()
            val email = acc?.email.orEmpty()
            // Langsung lanjut — nama/foto akun diambil di belakang layar
            // (endpoint account_menu bisa lambat; jangan tahan layar login).
            YouTubeSession.saveAccount(
                context,
                acc?.displayName ?: email.substringBefore("@"),
                "",
                email,
            )
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                val (name, photo) = runCatching { TvAuth.accountInfo(token) }.getOrDefault("" to "")
                if (name.isNotBlank()) YouTubeSession.saveAccount(context, name, photo, email)
            }
            phase = "success"
            delay(900)
            onSuccess()
        }
    }

    fun startGoogle() {
        phase = "loading"
        authClient.authorize(authRequest)
            .addOnSuccessListener { handleResult(it) }
            .addOnFailureListener { e ->
                if (e is ApiException && e.status.hasResolution()) {
                    resolutionLauncher.launch(
                        IntentSenderRequest.Builder(e.status.resolution!!.intentSender).build(),
                    )
                } else {
                    errorMsg = friendlyError(e)
                    phase = "error"
                }
            }
    }

    handleResultFn = { handleResult(it) }

    // ── Jalur TV (cadangan, tanpa perlu setup Cloud Console) ──
    var code by remember { mutableStateOf<TvAuth.DeviceCode?>(null) }
    var remainingSec by remember { mutableLongStateOf(0L) }
    var attempt by remember { mutableStateOf(0) }

    LaunchedEffect(attempt, mode) {
        if (mode != "tv") return@LaunchedEffect
        phase = "loading"
        try {
            val c = TvAuth.requestCode()
            code = c
            remainingSec = c.expiresInSec.toLong()
            phase = "code"
        } catch (e: Exception) {
            errorMsg = e.message ?: "Gagal meminta kode"
            phase = "error"
        }
    }

    LaunchedEffect(code) {
        val c = code ?: return@LaunchedEffect
        val deadline = System.currentTimeMillis() + c.expiresInSec * 1000L
        while (true) {
            delay(c.intervalSec * 1000L)
            remainingSec = ((deadline - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            if (remainingSec <= 0) {
                errorMsg = "Kode kedaluwarsa. Minta kode baru."
                phase = "error"
                return@LaunchedEffect
            }
            try {
                val tokens = TvAuth.pollToken(c.deviceCode)
                if (tokens != null) {
                    YouTubeSession.saveTokens(context, tokens.accessToken, tokens.refreshToken)
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        val (name, photo) = runCatching { TvAuth.accountInfo(tokens.accessToken) }
                            .getOrDefault("" to "")
                        if (name.isNotBlank()) YouTubeSession.saveAccount(context, name, photo)
                    }
                    phase = "success"
                    delay(1100)
                    onSuccess()
                    return@LaunchedEffect
                }
            } catch (e: Exception) {
                errorMsg = e.message ?: "Login ditolak"
                phase = "error"
                return@LaunchedEffect
            }
        }
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "cardScale",
    )
    val cardAlpha by animateFloatAsState(if (entered) 1f else 0f, label = "cardAlpha")
    val successScale by animateFloatAsState(
        targetValue = if (phase == "success") 1f else 0.4f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "successScale",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { if (mode == "tv") mode = "google" else onBack() }) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            Text(
                "Masuk dengan Google",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }

        Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                        alpha = cardAlpha
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainer)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    phase == "success" -> {
                        Box(
                            Modifier
                                .size(72.dp)
                                .graphicsLayer { scaleX = successScale; scaleY = successScale }
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("Terhubung", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            YouTubeSession.state.value.accountName.ifBlank { "Akun Google aktif" },
                            fontSize = 14.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    phase == "loading" && mode == "google" -> {
                        CircularProgressIndicator(color = MiuixTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Text("Menghubungkan…", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    phase == "error" -> {
                        Text("Tidak bisa masuk", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            errorMsg,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = { if (mode == "tv") attempt++ else startGoogle() },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MiuixTheme.colorScheme.primary,
                                contentColor = MiuixTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Coba lagi", modifier = Modifier.padding(start = 6.dp), fontSize = 14.sp)
                        }
                        TextButton(onClick = { mode = "tv"; attempt++ }) {
                            Text("Gunakan kode TV", color = MiuixTheme.colorScheme.primary, fontSize = 13.sp)
                        }
                    }
                    mode == "tv" && phase == "code" -> {
                        val c = code
                        if (c != null) {
                            Text("Kode perangkat", fontSize = 13.sp, letterSpacing = 0.5.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = c.userCode,
                                fontSize = 33.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 2.sp,
                                color = MiuixTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(22.dp))
                            StepRow(Icons.Rounded.Language, "Buka youtube.com/activate di browser")
                            Spacer(Modifier.height(10.dp))
                            StepRow(Icons.Rounded.Keyboard, "Masukkan kode di atas")
                            Spacer(Modifier.height(10.dp))
                            StepRow(Icons.Rounded.AccountCircle, "Pilih akun Google Anda")
                            Spacer(Modifier.height(24.dp))
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/activate")))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MiuixTheme.colorScheme.primary,
                                    contentColor = MiuixTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text("Buka youtube.com/activate", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Menunggu aktivasi • ${remainingSec / 60}:${"%02d".format(remainingSec % 60)}",
                                    fontSize = 12.5.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                    else -> {
                        // Satu tombol jelas; bottom sheet akun dirender Google.
                        Box(
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("Masuk dengan Google", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pilih akun Anda untuk melanjutkan ke Serenade.\nRekomendasi mengikuti selera Anda.",
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = { startGoogle() },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MiuixTheme.colorScheme.primary,
                                contentColor = MiuixTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text("Lanjut dengan Google", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { mode = "tv"; attempt++ }) {
                            Text("Gunakan kode TV", color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun friendlyError(e: Exception): String {
    val msg = e.message.orEmpty()
    val unregistered = msg.contains("UnregisteredOnApiConsole", ignoreCase = true) ||
        (e is ApiException && e.status.statusCode == 10)
    return if (unregistered) {
        "Aplikasi belum terdaftar di Google Cloud Console (error UnregisteredOnApiConsole).\n\n" +
            "Yang perlu dikonfigurasi: OAuth client Android dengan packageName com.serenade.app " +
            "dan SHA-1 keystore aplikasi, di project yang sama dengan consent screen YouTube. " +
            "Detail di README repo.\n\nSementara: gunakan kode TV."
    } else if (e is ApiException) {
        "Google menolak (${e.status.statusCode}): ${msg.ifBlank { "coba lagi" }}"
    } else {
        msg.ifBlank { "Terjadi kesalahan. Coba lagi." }
    }
}

@Composable
private fun StepRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(MiuixTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(17.dp),
            )
        }
        Text(text, fontSize = 13.5.sp, lineHeight = 19.sp, color = MiuixTheme.colorScheme.onSurface)
    }
}