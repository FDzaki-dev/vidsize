package com.example.videoresizer

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.Window
import android.view.WindowManager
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.exoplayer.SeekParameters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val CONTROLS_TIMEOUT_MS = 3000L
private const val POSITION_POLL_MS = 100L
private const val SKIP_MS = 5000L
private const val MIN_BRIGHTNESS = 0.02f
private const val SWIPE_SPAN = 0.55f
private const val LEVEL_LINGER_MS = 800L
/** Latar bundar tombol putar/jeda dan lompat: nyaris transparan agar pratinjau tetap terlihat. */
private const val PLAYBACK_SCRIM_ALPHA = 0.12f
private const val NOTICE_LINGER_MS = 600L
private const val NOTICE_FADE_IN_MS = 120
private const val NOTICE_FADE_OUT_MS = 220
private const val SYSTEM_BRIGHTNESS_MAX = 255f
private val TIMELINE_HEIGHT = 48.dp

/**
 * Atribut audio kedua pemutar pratinjau. Dipasang dengan `handleAudioFocus = true` agar ExoPlayer meminta fokus audio saat memutar
 * (musik/video app lain berhenti) dan jeda sendiri bila fokus direbut app lain.
 */
internal val PREVIEW_AUDIO: AudioAttributes =
    AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()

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
    var chrome by remember { mutableStateOf(true) }
    var muted by remember { mutableStateOf(false) }
    var bottomBarPx by remember { mutableIntStateOf(0) }
    var topBarPx by remember { mutableIntStateOf(0) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ViewerWindow(barsVisible = chrome)
        val bottomBarHeight = with(LocalDensity.current) { bottomBarPx.toDp() }
        val topBarHeight = with(LocalDensity.current) { topBarPx.toDp() }
        val levels = rememberLevelState()
        val scope = rememberCoroutineScope()
        val notice = remember { NoticeState() }
        LaunchedEffect(notice.stamp) {
            delay(NOTICE_LINGER_MS)
            notice.visible = false
        }
        // Berlaku untuk usap maupun tombol panah: notifikasi muncul setelah halaman baru diam.
        var lastPage by remember { mutableIntStateOf(initialPage) }
        LaunchedEffect(pagerState.settledPage) {
            val page = pagerState.settledPage
            if (page != lastPage) {
                notice.switched(forward = page > lastPage, position = page + 1, total = entries.size)
                lastPage = page
            }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val index = pagerState.currentPage.coerceIn(0, entries.lastIndex)
            val current = entries[index]
            HorizontalPager(
                state = pagerState,
                key = { entries.getOrNull(it)?.id ?: it },
                pageSpacing = 16.dp,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val entry = entries.getOrNull(page) ?: return@HorizontalPager
                // Ruang bilah selalu dicadangkan (tampil atau tidak): pratinjau tak tertutup dan tak bergeser.
                val viewport = viewportFor(entry, topBarHeight, bottomBarHeight)
                ViewerPage(
                    entry = entry,
                    thumbnail = thumbnailFor(entry.id),
                    active = page == pagerState.settledPage,
                    state = PageState(chrome, muted, pagerState.isScrollInProgress, notice, levels, bottomBarHeight, viewport, { chrome = it }, { muted = it })
                )
            }
            Chrome(visible = chrome, modifier = Modifier.align(Alignment.TopCenter)) {
                ViewerTopBar(
                    createdAt = current.createdAt,
                    index = index,
                    total = entries.size,
                    modifier = Modifier.onSizeChanged { topBarPx = it.height },
                    onStep = { step ->
                        // `targetPage` agar ketukan beruntun terus maju walau animasi sebelumnya belum selesai.
                        val target = (pagerState.targetPage + step).coerceIn(0, entries.lastIndex)
                        scope.launch { pagerState.animateScrollToPage(target) }
                    },
                    onBack = onDismiss
                )
            }
            Chrome(visible = chrome, modifier = Modifier.align(Alignment.BottomCenter)) {
                ViewerBottomBar(actionsFor(current), Modifier.onSizeChanged { bottomBarPx = it.height })
            }
            // Indikator sejajar tombol jeda; hanya muncul saat usap, tak bergantung pada panel kontrol.
            Box(Modifier.fillMaxSize().padding(viewportFor(current, topBarHeight, bottomBarHeight))) {
                LevelIndicator(levels, LevelKind.BRIGHTNESS, Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
                LevelIndicator(levels, LevelKind.VOLUME, Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                NoticeBar(notice, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
            }
        }
    }
}

/** Area pratinjau di antara bilah; video menyisakan tempat untuk bilah waktu. */
private fun viewportFor(entry: VideoHistoryEntry, top: Dp, bottom: Dp) = PaddingValues(
    top = top,
    bottom = bottom + if (entry.kind.startsWith("GIF")) 0.dp else TIMELINE_HEIGHT
)

/** Keadaan tampilan yang dibagi penampil ke halaman aktif. */
private class PageState(
    val chrome: Boolean,
    val muted: Boolean,
    val scrolling: Boolean,
    val notice: NoticeState,
    val levels: LevelState,
    val bottomInset: Dp,
    val viewport: PaddingValues,
    val onChrome: (Boolean) -> Unit,
    val onMuted: (Boolean) -> Unit
)

@Composable
private fun Chrome(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.animation.AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        content()
    }
}

/** Waktu gaya jam ("0:07", "12:30", "1:02:09"). */
internal fun clockLabel(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) + 500L) / 1000L
    val hours = total / 3600
    val minutes = total / 60 % 60
    val seconds = (total % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}

/** "Hari ini", "Kemarin", atau tanggal lengkap; dipakai judul bagian grid dan bilah atas penampil. */
internal fun historyDayLabel(createdAt: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> "Hari ini"
        today.minusDays(1) -> "Kemarin"
        else -> day.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID")))
    }
}

/**
 * Jendela dialog seluas layar fisik. Jendela dialog bawaan menghindari bilah status dan poni, sehingga layar di belakangnya mengintip
 * di atas dan ukurannya berubah tiap bilah sistem tampil/sembunyi (isi "mendut"). `fitInsetsTypes = 0` + cutout ALWAYS membuat
 * ukurannya tetap. Dipakai penampil Riwayat dan layar penuh editor.
 */
internal fun Window.fillPhysicalScreen() {
    setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
    attributes = attributes.apply {
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
    // Warna bilah dari tema Activity akan menutup tepi atas/bawah dengan pita buram bila tak ditransparankan.
    @Suppress("DEPRECATION")
    statusBarColor = android.graphics.Color.TRANSPARENT
    @Suppress("DEPRECATION")
    navigationBarColor = android.graphics.Color.TRANSPARENT
    @Suppress("DEPRECATION")
    isStatusBarContrastEnforced = false
    @Suppress("DEPRECATION")
    isNavigationBarContrastEnforced = false
}

/** Jendela penampil: layar fisik penuh, ikon status terang, bilah sistem mengikuti kontrol. */
@Composable
private fun ViewerWindow(barsVisible: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window
    val controller = remember(window) { window?.let { WindowCompat.getInsetsController(it, view) } }
    DisposableEffect(window) {
        window?.fillPhysicalScreen()
        controller?.isAppearanceLightStatusBars = false
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose { }
    }
    LaunchedEffect(barsVisible) {
        val bars = WindowInsetsCompat.Type.systemBars()
        if (barsVisible) controller?.show(bars) else controller?.hide(bars)
    }
}

private val SideCutout: WindowInsets
    @Composable get() = WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)

private val TopScrim = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
private val BottomScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewerTopBar(
    createdAt: Long,
    index: Int,
    total: Int,
    modifier: Modifier,
    onStep: (Int) -> Unit,
    onBack: () -> Unit
) {
    val day = remember(createdAt) { historyDayLabel(createdAt) }
    val time = remember(createdAt) { SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date(createdAt)) }
    Row(
        modifier.fillMaxWidth().background(TopScrim).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).windowInsetsPadding(SideCutout).padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onClick = onBack)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(day, color = Color.White, style = MaterialTheme.typography.titleSmall)
            Text(time, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
        }
        // Satu entri (pratinjau hasil ekspor): tak ada yang bisa dipindah.
        if (total > 1) {
            BarButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Video sebelumnya", enabled = index > 0, alpha = 0.65f) { onStep(-1) }
            Text("${index + 1} / $total", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelMedium)
            BarButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Video berikutnya", enabled = index < total - 1, alpha = 0.65f) { onStep(1) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewerBottomBar(actions: HistoryEntryActions, modifier: Modifier = Modifier) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().background(BottomScrim).windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
            .windowInsetsPadding(SideCutout).padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BarAction(Icons.Filled.Share, "Bagikan", Modifier.weight(1f), actions.onShare)
        BarAction(Icons.Filled.Edit, "Edit ulang", Modifier.weight(1f), actions.onEditAgain)
        BarAction(Icons.Filled.Delete, "Hapus", Modifier.weight(1f), actions.onDelete)
        Box(Modifier.weight(1f)) {
            BarAction(Icons.Filled.MoreVert, "Lainnya", Modifier.fillMaxWidth()) { menuOpen = true }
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

/** Notifikasi singkat gaya snackbar. Lompatan searah yang beruntun dijumlahkan (5, 10, 15 dtk). */
@Stable
private class NoticeState {
    var text by mutableStateOf("")
        private set
    var icon by mutableStateOf(Icons.Filled.Forward5)
        private set
    var forward by mutableStateOf(true)
        private set
    var stamp by mutableIntStateOf(0)
        private set
    var visible by mutableStateOf(false)
    private var skippedMs = 0L

    fun skipped(deltaMs: Long) {
        val isForward = deltaMs > 0L
        val continued = visible && skippedMs > 0L && forward == isForward
        skippedMs = (if (continued) skippedMs else 0L) + abs(deltaMs)
        val sign = if (isForward) "+" else "\u2212"
        show(isForward, if (isForward) Icons.Filled.Forward5 else Icons.Filled.Replay5, "$sign${skippedMs / 1000} dtk")
    }

    fun switched(forward: Boolean, position: Int, total: Int) {
        skippedMs = 0L
        show(forward, if (forward) Icons.Filled.SkipNext else Icons.Filled.SkipPrevious, "$position / $total")
    }

    private fun show(isForward: Boolean, newIcon: ImageVector, message: String) {
        forward = isForward
        icon = newIcon
        text = message
        visible = true
        stamp++
    }
}

/** Penanda kecil dan redup: geser tipis dari sisi arah gerak (maju dari kanan, mundur dari kiri), lalu memudar. */
@Composable
private fun NoticeBar(notice: NoticeState, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = notice.visible,
        enter = fadeIn(tween(NOTICE_FADE_IN_MS)) + slideInHorizontally { if (notice.forward) it / 8 else -it / 8 },
        exit = fadeOut(tween(NOTICE_FADE_OUT_MS)),
        modifier = modifier
    ) {
        Row(
            Modifier.background(Color.Black.copy(alpha = 0.35f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(notice.icon, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
            Text(notice.text, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

private enum class LevelKind(val label: String) { BRIGHTNESS("Kecerahan"), VOLUME("Volume") }

/**
 * Kecerahan (hanya jendela penampil, jadi pulih sendiri saat ditutup) dan volume media yang diatur lewat usap vertikal.
 * Nilai awal selalu dibaca saat usapan mulai, jadi perubahan dari tombol fisik ikut terhitung.
 */
@Stable
private class LevelState(
    private val window: Window?,
    private val audio: AudioManager,
    private val systemBrightness: Float
) {
    var kind by mutableStateOf(LevelKind.BRIGHTNESS)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    var visible by mutableStateOf(false)
    var dragging by mutableStateOf(false)
        private set
    private var target = 0f
    private val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    fun start(newKind: LevelKind) {
        kind = newKind
        target = when (newKind) {
            LevelKind.BRIGHTNESS -> window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: systemBrightness
            LevelKind.VOLUME -> audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
        }.coerceIn(0f, 1f)
        level = target
        dragging = true
        visible = true
    }

    fun moveBy(delta: Float) {
        // `target` menyimpan nilai halus; volume sistem bertingkat sehingga geseran kecil tak boleh hilang.
        target = (target + delta).coerceIn(0f, 1f)
        when (kind) {
            LevelKind.BRIGHTNESS -> {
                level = target.coerceAtLeast(MIN_BRIGHTNESS)
                window?.let { it.attributes = it.attributes.apply { screenBrightness = level } }
            }
            LevelKind.VOLUME -> {
                // Ditolak sistem bila mode Jangan Ganggu aktif.
                runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (target * maxVolume).roundToInt(), 0) }
                    .onFailure { Log.w("VidsizeViewer", "setStreamVolume ditolak", it) }
                level = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
            }
        }
    }

    fun finish() {
        dragging = false
    }
}

/** Dipanggil di dalam isi Dialog agar `window` yang didapat adalah jendela penampil. */
@Composable
private fun rememberLevelState(): LevelState {
    val context = LocalContext.current
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    val state = remember(window) {
        LevelState(
            window = window,
            audio = context.getSystemService(AudioManager::class.java),
            systemBrightness = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) /
                SYSTEM_BRIGHTNESS_MAX
        )
    }
    LaunchedEffect(state, state.dragging) {
        if (!state.dragging && state.visible) {
            delay(LEVEL_LINGER_MS)
            state.visible = false
        }
    }
    return state
}

/** Usap vertikal: separuh kiri = kecerahan, separuh kanan = volume. Usap mendatar tetap milik pager. */
private fun Modifier.levelSwipe(levels: LevelState, hasAudio: Boolean, onVolumeStart: () -> Unit): Modifier =
    pointerInput(levels, hasAudio) {
        var active = false
        detectVerticalDragGestures(
            onDragStart = { offset ->
                val kind = if (offset.x < size.width / 2f) LevelKind.BRIGHTNESS else LevelKind.VOLUME
                active = kind == LevelKind.BRIGHTNESS || hasAudio
                if (active) {
                    if (kind == LevelKind.VOLUME) onVolumeStart()
                    levels.start(kind)
                }
            },
            onDragEnd = { levels.finish() },
            onDragCancel = { levels.finish() },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                if (active) levels.moveBy(-dragAmount / (size.height * SWIPE_SPAN))
            }
        )
    }

/** Indikator vertikal ramping: ikon, batang, persen, label. */
@Composable
private fun LevelIndicator(levels: LevelState, kind: LevelKind, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = levels.visible && levels.kind == kind,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        // Saat memudar keluar setelah pindah sisi, `level` sudah milik sisi lain: tahan nilai terakhir sisi ini.
        var shown by remember { mutableFloatStateOf(levels.level) }
        if (levels.kind == kind) shown = levels.level
        val percent = "${(shown * 100).roundToInt()}%"
        val icon = when {
            kind == LevelKind.BRIGHTNESS -> Icons.Filled.BrightnessMedium
            shown > 0f -> Icons.AutoMirrored.Filled.VolumeUp
            else -> Icons.AutoMirrored.Filled.VolumeOff
        }
        Column(
            Modifier
                .widthIn(min = 72.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp, vertical = 12.dp)
                .semantics { contentDescription = "${kind.label} $percent" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Box(
                Modifier.width(6.dp).height(112.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(shown).background(Color.White))
            }
            Text(percent, color = Color.White, style = MaterialTheme.typography.labelMedium)
            Text(kind.label, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = label, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BarButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    alpha: Float = 1f,
    shadow: Boolean = false,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier.size(48.dp),
        enabled = enabled
    ) {
        val tint = Color.White.copy(alpha = if (enabled) alpha else 0.25f)
        if (shadow) ShadowedIcon(icon, label, tint) else Icon(icon, contentDescription = label, tint = tint)
    }
}

/** Ikon dengan bayangan tipis (salinan gelap bergeser, tanpa blur) agar terbaca di video terang. */
@Composable
private fun ShadowedIcon(icon: ImageVector, description: String, tint: Color, modifier: Modifier = Modifier) {
    Box {
        Icon(icon, contentDescription = null, tint = Color.Black.copy(alpha = 0.45f), modifier = modifier.offset(x = 1.dp, y = 1.5.dp))
        Icon(icon, contentDescription = description, tint = tint, modifier = modifier)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, contentDescription = null) }, onClick = onClick)
}

@Composable
private fun ViewerPage(entry: VideoHistoryEntry, thumbnail: Bitmap?, active: Boolean, state: PageState) {
    // Berkas privat dulu (cepat); salinan Galeri bila cache sudah dibersihkan.
    val uri by produceState<Uri?>(initialValue = null, entry.id) {
        value = withContext(Dispatchers.IO) {
            val file = File(entry.outputFilePath)
            if (file.isFile && file.length() > 0L) Uri.fromFile(file) else entry.publicUri?.let { Uri.parse(it) }
        }
    }
    val latest by rememberUpdatedState(state)
    val hasAudio = !entry.kind.startsWith("GIF")
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onTap = { latest.onChrome(!latest.chrome) }) }
            .levelSwipe(state.levels, hasAudio) { latest.onMuted(false) },
        contentAlignment = Alignment.Center
    ) {
        val source = uri
        when {
            active && source != null && entry.kind.startsWith("GIF") -> GifPage(source, Modifier.fillMaxSize().padding(state.viewport))
            active && source != null -> VideoPage(source, state)
            thumbnail != null -> Image(
                bitmap = remember(thumbnail) { thumbnail.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(state.viewport)
            )
        }
    }
}

@Composable
private fun GifPage(uri: Uri, modifier: Modifier) {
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
        modifier = modifier
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPage(uri: Uri, state: PageState) {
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
    var scrubbing by remember(uri) { mutableStateOf(false) }
    var positionMs by remember(uri) { mutableLongStateOf(0L) }
    var durationMs by remember(uri) { mutableLongStateOf(0L) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(player, owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                player.pause()
                playing = false
            }
        }
        owner.lifecycle.addObserver(observer)
        // Fokus audio direbut/ditolak -> ExoPlayer jeda sendiri; tombol harus ikut.
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playing = playWhenReady
            }
        }
        player.addListener(listener)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    // Dibisukan = tak meminta fokus, sehingga musik app lain tetap jalan.
    LaunchedEffect(player, state.muted) {
        player.volume = if (state.muted) 0f else 1f
        player.setAudioAttributes(PREVIEW_AUDIO, !state.muted)
    }
    // Posisi hanya dipantau selama kontrol terlihat.
    LaunchedEffect(player, state.chrome, playing) {
        do {
            durationMs = player.duration.coerceAtLeast(0L)
            if (!scrubbing) positionMs = player.currentPosition
            delay(POSITION_POLL_MS)
        } while (durationMs == 0L || (state.chrome && playing))
    }
    val touchExploration = remember {
        context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    }
    LaunchedEffect(state.chrome, playing, scrubbing, state.scrolling, state.notice.stamp) {
        if (state.chrome && playing && !scrubbing && !state.scrolling && !touchExploration) {
            delay(CONTROLS_TIMEOUT_MS)
            state.onChrome(false)
        }
    }

    fun seekTo(ms: Long, exact: Boolean) {
        player.setSeekParameters(if (exact) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC)
        // Durasi langsung dari pemutar: nilai `durationMs` bisa belum terisi saat kontrol tersembunyi.
        positionMs = ms.coerceIn(0L, player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE)
        player.seekTo(positionMs)
    }
    fun skip(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs, exact = true)
        state.notice.skipped(deltaMs)
    }
    val latestSkip by rememberUpdatedState(::skip)
    fun togglePlay() {
        playing = !playing
        player.playWhenReady = playing
    }

    val latest by rememberUpdatedState(state)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        key(player) {
            AndroidView(
                factory = { PlayerView(it).apply { this.player = player; useController = false } },
                modifier = Modifier.fillMaxSize().padding(state.viewport)
            )
        }
        // Ketuk = tampil/sembunyi kontrol; ketuk ganda kiri/kanan = lompat 5 detik.
        Box(
            Modifier.fillMaxSize().pointerInput(player) {
                detectTapGestures(
                    onTap = { latest.onChrome(!latest.chrome) },
                    onDoubleTap = { offset ->
                        latestSkip(if (offset.x < size.width / 2f) -SKIP_MS else SKIP_MS)
                    }
                )
            }
        )
        Chrome(visible = state.chrome, modifier = Modifier.padding(state.viewport)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BarButton(
                    Icons.Filled.Replay5, "Mundur 5 detik", Modifier.background(Color.Black.copy(alpha = PLAYBACK_SCRIM_ALPHA), CircleShape), shadow = true
                ) {
                    skip(-SKIP_MS)
                }
                IconButton(
                    onClick = { togglePlay() },
                    modifier = Modifier.size(72.dp).background(Color.Black.copy(alpha = PLAYBACK_SCRIM_ALPHA), CircleShape)
                ) {
                    ShadowedIcon(
                        icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        description = if (playing) "Jeda" else "Putar",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
                BarButton(
                    Icons.Filled.Forward5, "Maju 5 detik", Modifier.background(Color.Black.copy(alpha = PLAYBACK_SCRIM_ALPHA), CircleShape), shadow = true
                ) {
                    skip(SKIP_MS)
                }
            }
        }
        Chrome(visible = state.chrome, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = state.bottomInset)) {
            Timeline(
                positionMs = positionMs,
                durationMs = durationMs,
                muted = state.muted,
                onMute = { state.onMuted(!state.muted) },
                onScrub = { scrubbing = true; seekTo(it, exact = false) },
                onScrubEnd = { seekTo(positionMs, exact = true); scrubbing = false }
            )
        }
    }
}

/** Slider garis tipis bertombol bulat untuk bilah waktu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThinSlider(
    fraction: Float,
    description: String,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Slider(
        value = fraction,
        onValueChange = onChange,
        onValueChangeFinished = onFinished,
        enabled = enabled,
        modifier = modifier.semantics { contentDescription = description },
        thumb = { Box(Modifier.size(14.dp).background(Color.White, CircleShape)) },
        track = {
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f))) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Color.White))
            }
        }
    )
}

/** Bilah geser waktu: posisi, garis tipis bertombol bulat, durasi, dan bisukan. */
@Composable
private fun Timeline(
    positionMs: Long,
    durationMs: Long,
    muted: Boolean,
    onMute: () -> Unit,
    onScrub: (Long) -> Unit,
    onScrubEnd: () -> Unit
) {
    val total = durationMs.coerceAtLeast(1L).toFloat()
    val fraction = (positionMs / total).coerceIn(0f, 1f)
    Row(
        Modifier.fillMaxWidth().height(TIMELINE_HEIGHT).windowInsetsPadding(SideCutout).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(clockLabel(positionMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
        ThinSlider(
            fraction = fraction,
            description = "Geser waktu video",
            onChange = { onScrub((it * total).toLong()) },
            onFinished = onScrubEnd,
            modifier = Modifier.weight(1f),
            enabled = durationMs > 0L
        )
        Text(clockLabel(durationMs), color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelMedium)
        BarButton(
            if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            if (muted) "Bunyikan" else "Bisukan",
            onClick = onMute
        )
    }
}
