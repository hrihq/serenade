package com.serenade.app.ui.features.recap

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenade.app.data.Song
import com.serenade.app.ui.components.pressClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Kartu estetik: lagu (dari player) + foto latar pilihan + template.
 * Preview live, bagikan sebagai gambar 1080×1920.
 */
@Composable
fun AestheticCardScreen(
    song: Song,
    accent: Int,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val templates = remember { AestheticCard.TEMPLATE_NAMES.split(",") }
    var template by remember { mutableIntStateOf(1) }
    var photoPath by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(true) }
    var sharing by remember { mutableStateOf(false) }

    val primary = MiuixTheme.colorScheme.primary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val variant = MiuixTheme.colorScheme.onSurfaceVariantSummary

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val f = java.io.File(context.cacheDir, "aesthetic_photo.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        f.outputStream().use { input.copyTo(it) }
                    }
                    withContext(Dispatchers.Main) { photoPath = f.absolutePath }
                }
            }
        }
    }

    LaunchedEffect(template, photoPath) {
        rendering = true
        preview = withContext(Dispatchers.IO) {
            runCatching { AestheticCard.render(context, song, photoPath, template, accent) }.getOrNull()
        }
        rendering = false
    }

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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = onSurface)
            }
            Text("Kartu estetik", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        }

        Column(
            Modifier.padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "${song.title} — ${song.artist}",
                fontSize = 12.5.sp,
                color = variant,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            // Preview 9:16.
            Box(
                Modifier
                    .width(250.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                val p = preview
                if (p != null) {
                    Image(
                        bitmap = p.asImageBitmap(),
                        contentDescription = "Preview kartu",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (rendering) {
                    CircularProgressIndicator(color = primary, modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                }
            }
            Spacer(Modifier.height(16.dp))

            // Template.
            Text("Template", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = variant, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                templates.forEachIndexed { i, name ->
                    val selected = template == i
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) primary.copy(alpha = 0.16f) else MiuixTheme.colorScheme.surfaceContainerHigh)
                            .pressClickable(onClick = { template = i })
                            .padding(horizontal = 15.dp, vertical = 9.dp),
                    ) {
                        Text(
                            name,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) primary else variant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            // Foto latar.
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .pressClickable(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Image, null, tint = onSurface, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            if (photoPath == null) "Pilih foto latar" else "Ganti foto",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = onSurface,
                        )
                    }
                }
                if (photoPath != null) {
                    Text(
                        "Hapus",
                        fontSize = 12.5.sp,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier
                            .pressClickable(onClick = { photoPath = null })
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    )
                } else {
                    Text("Tanpa foto: artwork lagu", fontSize = 11.5.sp, color = variant)
                }
            }
            Spacer(Modifier.height(20.dp))

            // Bagikan.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(primary)
                    .pressClickable(onClick = {
                        if (!sharing) {
                            sharing = true
                            scope.launch {
                                val bmp = withContext(Dispatchers.IO) {
                                    runCatching { AestheticCard.render(context, song, photoPath, template, accent) }.getOrNull()
                                }
                                if (bmp != null) {
                                    RecapShareImage.share(context, bmp, null, "${song.title} — ${song.artist}")
                                }
                                sharing = false
                            }
                        }
                    })
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Share, null, tint = MiuixTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (sharing) "Menyiapkan…" else "Bagikan gambar",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
