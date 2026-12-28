package com.example.videoresizer

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.videoresizer.ui.theme.ReliefIconButton
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Aksi satu entri Riwayat; satu sumber untuk kartu daftar, ubin grid, dan pratinjau layar penuh. */
internal class HistoryEntryActions(
    val onShare: () -> Unit,
    val onEditAgain: () -> Unit,
    val onOpenInGallery: (() -> Unit)?,
    val onShowDetail: () -> Unit,
    val onCopyName: () -> Unit,
    val onDelete: () -> Unit
)

/**
 * Pratinjau layar penuh ala Galeri: geser antar-entri, tanggal di atas, aksi di bawah. Video diputar berulang (ketuk = jeda),
 * GIF bergerak. Hanya halaman yang sedang diam yang memakai pemutar; halaman lain menampilkan thumbnail.
 */
@Composable
internal fun HistoryViewer(
    entries: List<VideoHistoryEntry>,
    startId: String,
    thumbnailFor: (String) -> Bitmap?,
    actionsFor: (VideoHistoryEntry) -> HistoryEntryActions,
    onDismiss: () -> Unit
) {
    if (entries.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val initialPage = remember { entries.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage) { entries.size }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ViewerWindow()
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
            val current = entries[pagerState.currentPage.coerceIn(0, entries.lastIndex)]
            ViewerTopBar(current.createdAt, onDismiss)
            HorizontalPager(
                state = pagerState,
                key = { entries.getOrNull(it)?.id ?: it },
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val entry = entries.getOrNull(page) ?: return@HorizontalPager
                ViewerPage(entry, thumbnailFor(entry.id), active = page == pagerState.settledPage)
            }
            ViewerBottomBar(actionsFor(current))
        }
    }
}

/** Jendela dialog selebar layar, hitam, dengan ikon status terang. */
@Composable
private fun ViewerWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        window?.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK))
        window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = false }
        onDispose { }
    }
}

@Composable
private fun ViewerTopBar(createdAt: Long, onBack: () -> Unit) {
    val locale = remember { Locale("id", "ID") }
    val date = remember(createdAt) { SimpleDateFormat("d MMM yyyy", locale).format(Date(createdAt)) }
    val time = remember(createdAt) { SimpleDateFormat("HH:mm", locale).format(Date(createdAt)) }
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BarButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
        Column(Modifier.padding(start = 8.dp)) {
            Text(date, color = Color.White, style = MaterialTheme.typography.titleSmall)
            Text(time, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ViewerBottomBar(actions: HistoryEntryActions) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarButton(Icons.Filled.Share, "Bagikan", actions.onShare)
        BarButton(Icons.Filled.Edit, "Edit ulang", actions.onEditAgain)
        BarButton(Icons.Filled.Delete, "Hapus", actions.onDelete)
        Box {
            BarButton(Icons.Filled.MoreVert, "Lainnya") { menuOpen = true }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                actions.onOpenInGallery?.let { open ->
                    MenuRow(Icons.Filled.PhotoLibrary, "Buka di Galeri") { menuOpen = false; open() }
                }
                MenuRow(Icons.Filled.ContentCopy, "Salin nama berkas") { menuOpen = false; actions.onCopyName() }
                MenuRow(Icons.Filled.Info, "Detail") { menuOpen = false; actions.onShowDetail() }
            }
        }
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    ReliefIconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = label, tint = Color.White)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, contentDescription = null) }, onClick = onClick)
}

@Composable
private fun ViewerPage(entry: VideoHistoryEntry, thumbnail: Bitmap?, active: Boolean) {
    // Berkas privat dulu (cepat); salinan Galeri bila cache sudah dibersihkan.
    val uri by produceState<Uri?>(initialValue = null, entry.id) {
        value = withContext(Dispatchers.IO) {
            val file = File(entry.outputFilePath)
            if (file.isFile && file.length() > 0L) Uri.fromFile(file) else entry.publicUri?.let { Uri.parse(it) }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val source = uri
        when {
            active && source != null && entry.kind.startsWith("GIF") -> GifPage(source)
            active && source != null -> VideoPage(source)
            thumbnail != null -> Image(
                bitmap = remember(thumbnail) { thumbnail.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun GifPage(uri: Uri) {
    val context = LocalContext.current
    val drawable by produceState<Drawable?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.contentResolver, uri)) }.getOrNull()
        }
    }
    AndroidView(
        factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        update = { view ->
            view.setImageDrawable(drawable)
            (drawable as? AnimatedImageDrawable)?.let {
                it.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                it.start()
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPage(uri: Uri) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }
    var playing by remember(uri) { mutableStateOf(true) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(player, owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                player.pause()
                playing = false
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        key(player) {
            AndroidView(
                factory = { PlayerView(it).apply { this.player = player; useController = false } },
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = if (playing) "Jeda" else "Putar"
            ) {
                playing = !playing
                player.playWhenReady = playing
            }
        )
        if (!playing) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(12.dp).size(40.dp)
            )
        }
    }
}
