package com.example.videoresizer

import com.example.videoresizer.ui.theme.reliefPress
import com.example.videoresizer.ui.theme.ReliefTextButton
import com.example.videoresizer.ui.theme.ReliefOutlinedButton
import com.example.videoresizer.ui.theme.ReliefIconButton
import com.example.videoresizer.ui.theme.ReliefButton
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.BrandingWatermark
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import kotlin.math.roundToInt
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.videoresizer.ui.theme.AppThemeStyle
import com.example.videoresizer.ui.theme.DepthCard
import com.example.videoresizer.ui.theme.DepthChip
import com.example.videoresizer.ui.theme.DepthIconButton
import com.example.videoresizer.ui.theme.DepthProgressBar
import com.example.videoresizer.ui.theme.DepthSize
import com.example.videoresizer.ui.theme.DepthSlider
import com.example.videoresizer.ui.theme.DepthSwitch
import com.example.videoresizer.ui.theme.DepthWell
import com.example.videoresizer.ui.theme.FitText
import com.example.videoresizer.ui.theme.LocalDepthSpec
import com.example.videoresizer.ui.theme.LocalThemeStyle
import com.example.videoresizer.ui.theme.VideoResizerTheme
import com.example.videoresizer.ui.theme.accentContent
import com.example.videoresizer.ui.theme.accentGradient
import com.example.videoresizer.ui.theme.themedShape
import com.example.videoresizer.ui.theme.RatioStrip
import com.example.videoresizer.ui.theme.SectionRule
import com.example.videoresizer.ui.theme.SummaryLine
import com.example.videoresizer.ui.theme.Viewfinder
import com.example.videoresizer.ui.theme.drawCompressSignature
import com.example.videoresizer.ui.theme.drawHistorySignature
import com.example.videoresizer.ui.theme.depthInset
import com.example.videoresizer.ui.theme.depthPressInput
import com.example.videoresizer.ui.theme.depthPressOverlay
import com.example.videoresizer.ui.theme.depthRaised
import com.example.videoresizer.ui.theme.rememberDepthPress
import com.example.videoresizer.ui.theme.DepthChipFlow
import com.example.videoresizer.ui.theme.GpuCachedLayer
import com.example.videoresizer.ui.theme.depthCardLayerMargin
import com.example.videoresizer.ui.theme.drawHeroArt
import com.example.videoresizer.ui.theme.rememberThemeBackdrop
import com.example.videoresizer.ui.theme.themeBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

private enum class ThemePreference { SYSTEM, LIGHT, DARK, MIDNIGHT_NEON, WARM_PAPER, MIDNIGHT_BLUE_GLASS, BURGUNDY_OLD_MONEY, COSMIC_ORANGE, MIDNIGHT_FOREST }
private enum class Screen { HOME, MAIN, STUDIO, BATCH, GIF, COMPRESSOR, LOGCAT, THEME }

private const val FRAME_STEP_CAP_NS = 24_000_000L

/** Batch 92: jumlah tahap komposisi bertahap `BatchScreen` (tahap 0 = kerangka ringan, 1..N = satu kelompok bagian per frame). */
private const val BATCH_LAST_STAGE = 6

/**
 * Batch 90: animasi dengan jam yang DIBATASI per frame (maks 24ms). Frame panjang (komposisi/gambar berat) tidak lagi membuat animasi
 * "melompat" ke ~70% setelah jeda (jam dinding AnimatedVisibility), melainkan berhenti sebentar lalu lanjut halus.
 */
private suspend fun animateShown(state: MutableFloatState, target: Float, durationMs: Int) {
    val from = state.floatValue
    val span = if (target > from) target - from else from - target
    if (span < 0.001f) {
        state.floatValue = target
        return
    }
    val totalNs = (durationMs * 1_000_000L * span).toLong().coerceAtLeast(1L)
    var elapsed = 0L
    var last = withFrameNanos { it }
    while (elapsed < totalNs) {
        val now = withFrameNanos { it }
        elapsed += minOf(now - last, FRAME_STEP_CAP_NS)
        last = now
        val t = (elapsed.toFloat() / totalNs).coerceIn(0f, 1f)
        state.floatValue = from + (target - from) * IosPushEasing.transform(t)
    }
    state.floatValue = target
}

/**
 * Batch 91: layar alat (push iOS). Menggantikan `AnimatedVisibility` (fade + lapisan offscreen layar-penuh + jam dinding yang "melompat"
 * setelah frame pertama yang berat). Isi dikomposisi LANGSUNG di frame ketukan dan terlihat sejak awal meluncur (Batch 90 menunda isi
 * sampai tiba -> layar kosong ~0,5 dtk, terbukti di video user). Jam animasi dibatasi 24ms/frame ([animateShown]) dan dimulai SETELAH
 * frame komposisi pertama, jadi tak ada lompatan; tanpa fade/offscreen. Saat keluar, isi tetap ada sampai habis meluncur. Kotak
 * pembungkus menelan sentuhan agar Beranda di bawahnya tak ikut terketuk.
 */
@Composable
private fun PushScreen(visible: Boolean, shown: MutableFloatState, content: @Composable () -> Unit) {
    var mounted by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            mounted = true
            animateShown(shown, 1f, IOS_PUSH_MS)
        } else if (mounted) {
            animateShown(shown, 0f, IOS_POP_MS)
            mounted = false
        }
    }
    if (visible || mounted) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = size.width * (1f - shown.floatValue) }
                // Batch 102 (user: gulir belum seluruhnya merespons): dulu node ini MENGONSUMSI semua perubahan pointer di pass Main.
                // Karena pass Main berjalan anak -> induk, konsumsi itu terlihat oleh anak di pass Final: deteksi seret (`verticalScroll`)
                // yg belum melewati touchSlop dibatalkan ("verifikasi tak ada yg mengonsumsi") dan ketukan yg berisi gerakan kecil
                // dibatalkan, jadi gulir/tombol di Batch/GIF/Kompres/Riwayat hanya hidup bila geseran pertama sudah besar. Memblokir
                // Beranda di bawahnya cukup dgn node pointer input KOSONG (hit-test tak meneruskan ke saudara di bawah; pola
                // `Surface` Material3) tanpa mengonsumsi apa pun.
                .pointerInput(Unit) {}
        ) {
            content()
        }
    }
}

private fun Screen.isTool(): Boolean =
    this == Screen.STUDIO || this == Screen.BATCH || this == Screen.GIF || this == Screen.COMPRESSOR || this == Screen.LOGCAT ||
        this == Screen.THEME

/**
 * Batch 81: status update TINGKAT-APLIKASI. Hidup di [VideoResizerApp] (akar), bukan di salah satu layar alat, supaya
 * bisa dibuka dari Beranda dan tetap utuh saat pindah layar. [Ready] = APK utuh sudah ada di cache (lihat
 * [AppUpdater.cachedApk]) sehingga memasang ulang TIDAK mengunduh ulang.
 */
private sealed class UpdateUi {
    object Idle : UpdateUi()
    object Checking : UpdateUi()
    data class Available(val info: AppUpdater.UpdateInfo) : UpdateUi()

    /** [progress] 0f..1f; -1f = ukuran total tak diketahui (indikator tak-tentu). */
    data class Downloading(val info: AppUpdater.UpdateInfo, val progress: Float) : UpdateUi()
    data class Ready(val info: AppUpdater.UpdateInfo, val apk: File) : UpdateUi()
    data class Failed(val message: String, val info: AppUpdater.UpdateInfo?) : UpdateUi()
}

/** Gaya yang benar-benar ditampilkan untuk [pref] (SSOT: akar app + pratinjau panel Tema). */
private fun styleFor(pref: ThemePreference, systemDark: Boolean): com.example.videoresizer.ui.theme.AppThemeStyle = when (pref) {
    ThemePreference.SYSTEM -> if (systemDark) com.example.videoresizer.ui.theme.AppThemeStyle.MIDNIGHT_BLUE_GLASS else com.example.videoresizer.ui.theme.AppThemeStyle.LIGHT
    ThemePreference.LIGHT -> com.example.videoresizer.ui.theme.AppThemeStyle.LIGHT
    ThemePreference.DARK -> com.example.videoresizer.ui.theme.AppThemeStyle.DARK
    ThemePreference.MIDNIGHT_NEON -> com.example.videoresizer.ui.theme.AppThemeStyle.MIDNIGHT_NEON
    ThemePreference.WARM_PAPER -> com.example.videoresizer.ui.theme.AppThemeStyle.WARM_PAPER
    ThemePreference.MIDNIGHT_BLUE_GLASS -> com.example.videoresizer.ui.theme.AppThemeStyle.MIDNIGHT_BLUE_GLASS
    ThemePreference.BURGUNDY_OLD_MONEY -> com.example.videoresizer.ui.theme.AppThemeStyle.BURGUNDY_OLD_MONEY
    ThemePreference.COSMIC_ORANGE -> com.example.videoresizer.ui.theme.AppThemeStyle.COSMIC_ORANGE
    ThemePreference.MIDNIGHT_FOREST -> com.example.videoresizer.ui.theme.AppThemeStyle.MIDNIGHT_FOREST
}

/** Label tema. Fungsi (bukan `val` daftar) supaya tak ada field statis yang bisa "bocor" (SpotBugs MS_EXPOSE_REP, run #22). */
private fun themeLabel(pref: ThemePreference): String = when (pref) {
    ThemePreference.SYSTEM -> "Ikuti sistem"
    ThemePreference.LIGHT -> "Terang"
    ThemePreference.DARK -> "Gelap"
    ThemePreference.MIDNIGHT_NEON -> "Synthwave Noir"
    ThemePreference.WARM_PAPER -> "Warm Paper"
    ThemePreference.MIDNIGHT_BLUE_GLASS -> "Midnight Blue Glass"
    ThemePreference.BURGUNDY_OLD_MONEY -> "Burgundy Old Money"
    ThemePreference.COSMIC_ORANGE -> "Cosmic Dusk"
    ThemePreference.MIDNIGHT_FOREST -> "Nocturnal Mangrove"
}

// Kategorisasi panel setting ResizerScreen jadi tab (diminta user: "kategorikan
// jadi beberapa tab menu agar terlihat clean dan minimalis"). Murni state UI
// lokal ResizerScreen — tidak mengubah ResizeRequest/VideoResizer.kt sama
// sekali, cuma cara pengelompokan visual dari OptionSection/Column yang sudah
// ada sebelumnya (sebelumnya semua tampil sekaligus dalam satu scroll panjang).
private enum class ResizerSettingsTab(val label: String) {
    PRESET("Preset"),
    UKURAN("Ukuran"),
    KUALITAS("Kualitas"),
    OVERLAY("Overlay"),
    LAINNYA("Lainnya")
}

class MainActivity : ComponentActivity() {

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Batch 74 (guard "WindowInsets edge-to-edge"): jendela digambar di balik status/navigation bar sejak frame pertama.
        // Gaya bar mengikuti tema aplikasi lewat `VideoResizerTheme` (DisposableEffect -> enableEdgeToEdge); inset ditangani
        // Scaffold/TopAppBar (status bar), `padding(padding)` tiap layar (bar bawah), dan Surface akar di bawah (keyboard + cutout).
        enableEdgeToEdge()
        applyHighestRefreshRate()
        setContent {
            // Batch 57 (root-cause fix — user: "regresi persisten pada theme
            // yang di select user"): this used to be `remember { mutableStateOf(
            // ThemePreference.MIDNIGHT_BLUE_GLASS) }` with NOTHING reading from
            // or writing to storage anywhere — onThemePrefChange only ever
            // updated this in-memory Compose state. Not a platform-behavior
            // guess like the GIF issue: this one is a plain, deterministic
            // "persistence was never wired up" bug, confirmed by reading every
            // call site of `themePref`/`onThemePrefChange` in this file. Every
            // app restart (and every activity recreation, e.g. rotation, since
            // this state lives directly in onCreate's setContent) silently
            // reset the user's choice back to the hardcoded default. Reuses
            // the same "video_resizer_prefs" SharedPreferences file already
            // used elsewhere in this Activity (see ResizerScreen/StudioScreen)
            // rather than starting a second prefs file for one more key.
            val context = androidx.compose.ui.platform.LocalContext.current
            val themePrefsStore = remember { context.getSharedPreferences("video_resizer_prefs", android.content.Context.MODE_PRIVATE) }
            var themePref by remember {
                mutableStateOf(
                    themePrefsStore.getString("theme_preference", null)
                        ?.let { saved -> runCatching { ThemePreference.valueOf(saved) }.getOrNull() }
                        ?: ThemePreference.MIDNIGHT_BLUE_GLASS
                )
            }
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val resolvedStyle = styleFor(themePref, systemDark)

            // Batch 61: haptic bawaan Compose (TextHandleMove) terlalu tipis di HP; ganti SEKALI di akar supaya
            // semua titik panggil `LocalHapticFeedback.current` di bawahnya memakai getaran Vibrator (lihat Haptics.kt).
            val baseHaptic = LocalHapticFeedback.current
            val strongHaptic = remember(baseHaptic) { VibratorHapticFeedback(context, baseHaptic) }
            androidx.compose.runtime.CompositionLocalProvider(LocalHapticFeedback provides strongHaptic) {
                VideoResizerTheme(style = resolvedStyle, dynamicColor = false) {
                    // Batch 74: jendela tak lagi di-resize sistem saat keyboard muncul (decorFitsSystemWindows = false), jadi
                    // keyboard (imePadding) dan cutout layar samping (landscape) ditangani sekali di akar untuk semua layar.
                    Surface(
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .imePadding(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        VideoResizerApp(themePref = themePref, onThemePrefChange = {
                            themePref = it
                            themePrefsStore.edit().putString("theme_preference", it.name).apply()
                        }, onScreenChange = { currentTab = it })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighestRefreshRate()
        jankyFrames = 0
        sampledFrames = 0
        resumedAtMs = android.os.SystemClock.uptimeMillis()
        window.addOnFrameMetricsAvailableListener(frameListener, frameHandler)
    }

    override fun onPause() {
        window.removeOnFrameMetricsAvailableListener(frameListener)
        flushJankLog()
        super.onPause()
    }

    // Batch 88: pengatur refresh rate adaptif. Meminta 120Hz di GPU yang hanya sanggup ~60fps membuat irama frame TIDAK RATA
    // (120/60 bergantian = tersendat). Bila >= GOVERNOR_JANK_PERCENT% dari GOVERNOR_WINDOW frame berturut-turut melewati tenggatnya
    // (TOTAL_DURATION > DEADLINE, API 31), turunkan batas ke refresh rate berikutnya yang lebih rendah (resolusi sama) — irama
    // konsisten lebih baik daripada 120Hz yang patah-patah. Hanya turun (tanpa naik lagi) sampai app dibuka ulang.
    private var refreshCapHz = Float.MAX_VALUE
    private var jankyFrames = 0
    private var sampledFrames = 0
    private val frameHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val frameListener = android.view.Window.OnFrameMetricsAvailableListener { _, metrics, _ -> onFrameMetrics(metrics) }

    private var resumedAtMs = 0L

    /** Batch 106: layar yang sedang tampil (diisi [VideoResizerApp]); dipakai atribusi `tab=` di log jank. Hanya utas utama. */
    private var currentTab = "HOME"
    private val jankLog = StringBuilder()
    private var jankLogLines = 0

    private fun onFrameMetrics(metrics: android.view.FrameMetrics) {
        if (metrics.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME) != 0L) return
        val nowMs = android.os.SystemClock.uptimeMillis()
        val late = metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION) > metrics.getMetric(android.view.FrameMetrics.DEADLINE)
        if (late && jankLogLines < JANK_LOG_MAX_LINES) appendJankLine(metrics, nowMs)
        // Batch 104: frame hangat-awal (3 dtk pertama setelah onResume) tidak dihitung governor.
        if (nowMs - resumedAtMs < GOVERNOR_WARMUP_MS) return
        sampledFrames++
        if (late) jankyFrames++
        if (sampledFrames < GOVERNOR_WINDOW) return
        val janky = jankyFrames
        sampledFrames = 0
        jankyFrames = 0
        if (janky * 100 >= GOVERNOR_WINDOW * GOVERNOR_JANK_PERCENT) lowerRefreshCap()
    }

    @Suppress("USELESS_ELVIS")
    private fun lowerRefreshCap() {
        val currentDisplay = display ?: return
        val active = currentDisplay.mode
        val lower = currentDisplay.supportedModes
            .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
            .map { it.refreshRate }
            .filter { it >= GOVERNOR_MIN_HZ && it < currentDisplay.refreshRate - 1f }
            .maxOrNull()
            ?: return
        refreshCapHz = lower
        applyHighestRefreshRate()
    }

    /** Batch 104: satu baris MENTAH per frame lewat tenggat (nanodetik), tanpa tafsiran; dipakai untuk membaca fase mana yang berat. */
    private fun appendJankLine(m: android.view.FrameMetrics, nowMs: Long) {
        jankLogLines++
        jankLog.append("up=").append(nowMs)
            .append(" tab=").append(currentTab)
            .append(" hz=").append(display?.refreshRate)
            .append(" cap=").append(refreshCapHz)
            .append(" total=").append(m.getMetric(android.view.FrameMetrics.TOTAL_DURATION))
            .append(" deadline=").append(m.getMetric(android.view.FrameMetrics.DEADLINE))
            .append(" input=").append(m.getMetric(android.view.FrameMetrics.INPUT_HANDLING_DURATION))
            .append(" anim=").append(m.getMetric(android.view.FrameMetrics.ANIMATION_DURATION))
            .append(" layout=").append(m.getMetric(android.view.FrameMetrics.LAYOUT_MEASURE_DURATION))
            .append(" draw=").append(m.getMetric(android.view.FrameMetrics.DRAW_DURATION))
            .append(" sync=").append(m.getMetric(android.view.FrameMetrics.SYNC_DURATION))
            .append(" cmd=").append(m.getMetric(android.view.FrameMetrics.COMMAND_ISSUE_DURATION))
            .append(" swap=").append(m.getMetric(android.view.FrameMetrics.SWAP_BUFFERS_DURATION))
            .append(" gpu=").append(m.getMetric(android.view.FrameMetrics.GPU_DURATION))
            .append('\n')
    }

    private fun flushJankLog() {
        if (jankLogLines == 0) return
        val header = buildString {
            appendLine("=== Vidsize frame-metrics log (nanodetik) ===")
            appendLine("Device model: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Frames logged: $jankLogLines")
            // Batch 105: keadaan bake kedalaman saat log ditulis (evictions/directDraws > 0 = elemen jatuh ke gambar langsung yang berat).
            appendLine("Bake: ${com.example.videoresizer.ui.theme.DepthBakery.stats()}")
            display?.supportedModes?.forEach { appendLine("Mode: ${it.physicalWidth}x${it.physicalHeight} @${it.refreshRate}") }
            appendLine()
        }
        CrashLogger.logRaw(this, "jank", header + jankLog.toString())
        jankLog.setLength(0)
        jankLogLines = 0
    }

    /**
     * Batch 85 (user: "app cuman lock di 60hz, tidak bisa lebih"): akar masalah = TIDAK ADA kode yang meminta refresh rate
     * tinggi. Tanpa permintaan, banyak perangkat (mode "Otomatis/Adaptif" OEM) menahan app yang tak dikenalnya di 60Hz.
     * Meminta mode layar dengan refresh rate TERTINGGI pada resolusi fisik yang SAMA (tanpa ganti resolusi) lewat
     * `preferredDisplayModeId` + `preferredRefreshRate`. Dipanggil di onCreate dan onResume (layar bisa berganti: foldable/eksternal).
     * Hanya permintaan: bila pengaturan sistem (Hemat baterai / "Standar" 60Hz) melarang, sistem tetap menang.
     */
    @Suppress("USELESS_ELVIS")
    private fun applyHighestRefreshRate() {
        val currentDisplay = display ?: return
        val active = currentDisplay.mode
        val best = currentDisplay.supportedModes
            .filter { it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight }
            .filter { it.refreshRate <= refreshCapHz + 0.5f }
            .maxByOrNull { it.refreshRate }
            ?: return
        val params = window.attributes
        if (params.preferredDisplayModeId == best.modeId) return
        params.preferredDisplayModeId = best.modeId
        params.preferredRefreshRate = best.refreshRate
        window.attributes = params
    }
}

private fun formatSeconds(ms: Long): String {
    val totalSeconds = ms / 1000.0
    return String.format(Locale.US, "%.1fs", totalSeconds)
}

/**
 * Small square preview thumbnail for a picked watermark image. Deliberately
 * hand-rolled with [BitmapFactory] instead of pulling in an image-loading
 * library (Coil/Glide) just for one 56dp thumbnail — this project has zero
 * such dependencies today, and adding one for a single use site isn't worth
 * the extra Gradle dependency surface / APK size.
 */
@Composable
private fun AsyncThumbnail(uri: Uri) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

/** Human-readable file size (e.g. "12.3 MB"), used for the quality/bitrate size estimate. */
private fun formatFileSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

/** Holds settings that Studio's "Edit ulang" can hand back to the main screen. */
private data class PrefillSettings(
    val uri: Uri,
    val aspectRatio: AspectRatioOption,
    val resolution: ResolutionOption,
    val rotation: RotationOption,
    val muteAudio: Boolean,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val resizeMode: ResizeMode,
    val customWidth: Int?,
    val customHeight: Int?,
    val quality: QualityOption,
    val customBitrateKbps: Int?,
    val watermarkUri: Uri?,
    val watermarkPosition: WatermarkPosition,
    val watermarkOpacityPercent: Int,
    val watermarkScalePercent: Int,
    val captionText: String?,
    val captionPosition: WatermarkPosition,
    val flip: FlipOption,
    val frameRate: FrameRateOption
)

/**
 * GifScreen's counterpart to [PrefillSettings] — deliberately a separate,
 * much smaller data class rather than reusing/extending PrefillSettings:
 * GIF export has its own narrower setting set (fps/width, no
 * resolution/quality/watermark/etc.) and its own screen, so there's no
 * shared structure worth factoring out beyond the source video identity.
 */
private data class GifPrefill(
    val uri: Uri,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val fps: Int? = null,
    val targetWidth: Int? = null
)

/**
 * Batch 131: pengisi awal CompressorScreen (meniru [GifPrefill]) untuk "Edit ulang" Riwayat. [trimEndMs] <= [trimStartMs] = seluruh video.
 */
private data class CompressPrefill(
    val uri: Uri,
    val trimStartMs: Long,
    val trimEndMs: Long
)

/**
 * Batch 131: pilihan lembar "Edit ulang" Riwayat. Awalan `RESULT_` = berkas HASIL entri dibuka sebagai sumber baru; `SOURCE_`/`*_SAME` = video
 * sumber asli entri. Setiap pilihan hanya membuka layar dengan sumber terisi: ekspor berikutnya SELALU berkas baru (nama UUID baru di cache +
 * baris MediaStore + entri Riwayat baru), jadi berkas hasil/sumber sebelumnya tak pernah tertimpa.
 */
private enum class ReeditAction(val label: String, val hint: String, val usesResult: Boolean) {
    RESIZE_SAME("Resize ulang", "Video sumber asli + pengaturan sebelumnya", false),
    GIF_SAME("Atur ulang GIF", "Video sumber asli + fps & lebar sebelumnya", false),
    RESULT_RESIZE("Edit hasil ini", "Potong, putar, flip, watermark, caption, fps dari hasil", true),
    RESULT_COMPRESS("Kompres hasil ini", "Perkecil ukuran berkas hasil", true),
    RESULT_GIF("Jadikan GIF dari hasil ini", "Buka hasil di Video ke GIF", true),
    SOURCE_RESIZE("Resize video sumber", "Video sumber asli, pengaturan baru", false),
    SOURCE_COMPRESS("Kompres video sumber", "Video sumber asli, potongan sama", false),
    SOURCE_GIF("Jadikan GIF dari video sumber", "Video sumber asli, potongan sama", false);

    companion object {
        /** Urutan pilihan per jenis entri. GIF: hasilnya bukan video, jadi hanya turunan dari video sumber. */
        fun forKind(kind: String): List<ReeditAction> = when (kind) {
            "GIF" -> listOf(GIF_SAME, SOURCE_RESIZE, SOURCE_COMPRESS)
            "COMPRESS" -> listOf(SOURCE_COMPRESS, RESULT_RESIZE, RESULT_GIF, SOURCE_RESIZE, SOURCE_GIF)
            else -> listOf(RESIZE_SAME, RESULT_RESIZE, RESULT_COMPRESS, RESULT_GIF, SOURCE_COMPRESS, SOURCE_GIF)
        }
    }
}

/** Batch 131: [PrefillSettings] bawaan (semua pengaturan standar) untuk membuka [uri] di Resizer sebagai sumber baru; [trimEndMs] <= [trimStartMs] = seluruh video. */
private fun freshResizePrefill(uri: Uri, trimStartMs: Long, trimEndMs: Long): PrefillSettings = PrefillSettings(
    uri = uri,
    aspectRatio = AspectRatioOption.ORIGINAL,
    resolution = ResolutionOption.ORIGINAL,
    rotation = RotationOption.NONE,
    muteAudio = false,
    trimStartMs = trimStartMs,
    trimEndMs = trimEndMs,
    resizeMode = ResizeMode.CROP,
    customWidth = null,
    customHeight = null,
    quality = QualityOption.ORIGINAL,
    customBitrateKbps = null,
    watermarkUri = null,
    watermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
    watermarkOpacityPercent = 70,
    watermarkScalePercent = 18,
    captionText = null,
    captionPosition = WatermarkPosition.BOTTOM_RIGHT,
    flip = FlipOption.NONE,
    frameRate = FrameRateOption.ORIGINAL
)

/** Batch 131: rentang trim 0..1 dari pengisi awal. [endMs] <= [startMs] atau durasi tak valid = seluruh video; selain itu rentang tersimpan, dijepit ke 0..1. */
private fun prefillTrimRange(startMs: Long, endMs: Long, durationMs: Long): ClosedFloatingPointRange<Float> {
    if (durationMs <= 0L || endMs <= startMs) return 0f..1f
    return (startMs.toFloat() / durationMs).coerceIn(0f, 1f)..(endMs.toFloat() / durationMs).coerceIn(0f, 1f)
}

/**
 * iOS-style push/pop transition constants (Batch 42). Screen switches
 * used to be an instant `if (condition) { Screen(...) }` cut — zero
 * animation, which reads as abrupt/unpolished compared to iOS's
 * UINavigationController push (new screen slides in from the right
 * over ~350ms on an ease-in-out curve, slightly faster on the way back).
 * These are shared by every full-screen overlay (Batch/GIF/Compressor/
 * Studio) so the whole app feels consistent, not just one screen.
 */
// Batch 87: kurva navigasi iOS sungguhan (cubic-bezier 0.32,0.72,0,1: cepat di awal, mendarat lembut) menggantikan ease-in-out generik.
private val IosPushEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val IOS_PUSH_MS = 420
private const val FILMSTRIP_FRAMES = 8
private const val KEY_HISTORY_GRID = "history_grid_mode"
private const val HISTORY_TILE_MIN_DP = 112
private const val HISTORY_THUMB_PX = 360
private val TileLabelShadow = androidx.compose.ui.graphics.Shadow(color = Color.Black, blurRadius = 6f)
private const val IOS_POP_MS = 360
private const val LOG_TAG = "VidsizeMain"
private const val GOVERNOR_WINDOW = 120
private const val GOVERNOR_JANK_PERCENT = 30

// Batch 104: governor TIDAK pernah menurunkan ke bawah 60Hz (mode 30/48Hz pada panel LTPO/OEM membuat gulir terasa ditahan) dan
// tidak menghitung frame hangat-awal (bake kedalaman + komposisi pertama selalu berat dan dulu menurunkan batas sejak detik pertama).
private const val GOVERNOR_MIN_HZ = 59f
private const val GOVERNOR_WARMUP_MS = 3_000L

// Batch 104: log metrik frame MENTAH (frame yang melewati tenggat) ke Documents/VideoResizer/logs/jank_*.txt, maks baris per sesi.
private const val JANK_LOG_MAX_LINES = 400

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoResizerApp(
    themePref: ThemePreference,
    onThemePrefChange: (ThemePreference) -> Unit,
    onScreenChange: (String) -> Unit = {}
) {
    var screen by remember { mutableStateOf(Screen.HOME) }
    // Batch 106: nama layar aktif dilaporkan ke Activity supaya tiap baris log jank memuat `tab=` (log lama tak bisa diatribusikan ke layar).
    LaunchedEffect(screen) { onScreenChange(screen.name) }
    var prefill by remember { mutableStateOf<PrefillSettings?>(null) }
    var gifPrefill by remember { mutableStateOf<GifPrefill?>(null) }
    var compressPrefill by remember { mutableStateOf<CompressPrefill?>(null) }
    var studioMessage by remember { mutableStateOf<String?>(null) }

    // Batch 81: hierarki navigasi 2 tingkat — Beranda (hub) -> alat. Gestur/tombol kembali dari Resizer dulu TIDAK
    // ditangani (keluar dari app, padahal Studio/Batch/GIF/Kompres kembali ke Beranda). Handler ini sengaja dipasang
    // SEBELUM `ResizerScreen` dikomposisi: handler yang dikomposisi belakangan menang, jadi konfirmasi "Batalkan
    // proses?" milik Resizer (isProcessing) dan pemilih video tetap didahulukan.
    androidx.activity.compose.BackHandler(enabled = screen == Screen.MAIN) { screen = Screen.HOME }

    // Batch 81: status update dipindah dari ResizerScreen ke akar (dulu "Cek update" hanya ada di menu titik-tiga
    // Resizer, dan dialognya hilang begitu pengguna keluar dari layar itu). `State` dibaca hanya di HomeScreen/
    // UpdateDialog supaya persen unduhan tak merekomposisi seluruh akar (termasuk ResizerScreen yang berat).
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val updateUi = remember { mutableStateOf<UpdateUi>(UpdateUi.Idle) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun installApk(info: AppUpdater.UpdateInfo, apk: File) {
        CrashLogger.nonFatal<Unit>(
            onFailure = { e ->
                CrashLogger.logCaught(context, "VideoResizerApp.installApk", e)
                updateUi.value = UpdateUi.Failed(e.message ?: "Gagal membuka pemasang", info)
            }
        ) {
            when {
                !AppUpdater.canInstall(context) -> AppUpdater.requestInstallPermission(context)
                // Sesi senyap pernah gagal di proses ini -> jalur pemasang sistem lama sebagai cadangan.
                SilentInstaller.failure.value != null -> AppUpdater.install(context, apk)
                else -> SilentInstaller.install(context, apk, userInitiated = true)
            }
        }
    }

    // Pemasangan menutup proses: hanya boleh saat di Beranda dan tak ada ekspor.
    fun safeToInstall(): Boolean = screen == Screen.HOME && !ExportForegroundService.isExporting

    fun startDownload(info: AppUpdater.UpdateInfo, auto: Boolean = false) {
        if (downloadJob?.isActive == true) return
        updateUi.value = UpdateUi.Downloading(info, -1f)
        downloadJob = scope.launch {
            CrashLogger.nonFatal<Unit>(
                onFailure = { e ->
                    if (e is kotlinx.coroutines.CancellationException) {
                        updateUi.value = UpdateUi.Available(info)
                        throw e
                    }
                    updateUi.value = UpdateUi.Failed(e.message ?: "Unduh gagal", info)
                }
            ) {
                val apk = AppUpdater.download(context, info) { p -> updateUi.value = UpdateUi.Downloading(info, p) }
                updateUi.value = UpdateUi.Ready(info, apk)
                when {
                    // Otomatis: izin belum ada -> tampilkan dialog sekali; bila sudah ada, dipasang saat app ditinggalkan.
                    auto -> showUpdateDialog = showUpdateDialog || (!AppUpdater.canInstall(context) && safeToInstall())
                    safeToInstall() -> installApk(info, apk)
                    else -> Unit
                }
            }
        }
    }

    fun checkForUpdate() {
        showUpdateDialog = false
        updateUi.value = UpdateUi.Checking
        scope.launch {
            when (val result = AppUpdater.check(context)) {
                is AppUpdater.CheckResult.Available -> {
                    val cached = AppUpdater.cachedApk(context, result.info)
                    updateUi.value = if (cached != null) UpdateUi.Ready(result.info, cached) else UpdateUi.Available(result.info)
                    showUpdateDialog = true
                }
                is AppUpdater.CheckResult.UpToDate -> {
                    AppUpdater.clearCache(context)
                    updateUi.value = UpdateUi.Idle
                    android.widget.Toast.makeText(context, "Vidsize sudah versi terbaru.", android.widget.Toast.LENGTH_SHORT).show()
                }
                is AppUpdater.CheckResult.Error -> {
                    updateUi.value = UpdateUi.Failed(result.message, null)
                    showUpdateDialog = true
                }
            }
        }
    }

    // Batch 139: cek + unduh otomatis sekali saat app dibuka (gagal = diam; tombol manual tetap ada).
    LaunchedEffect(Unit) {
        if (updateUi.value !is UpdateUi.Idle) return@LaunchedEffect
        updateUi.value = UpdateUi.Checking
        val result = AppUpdater.check(context)
        if (result is AppUpdater.CheckResult.Available) {
            val cached = AppUpdater.cachedApk(context, result.info)
            if (cached != null) {
                updateUi.value = UpdateUi.Ready(result.info, cached)
                if (!AppUpdater.canInstall(context) && safeToInstall()) showUpdateDialog = true
            } else {
                startDownload(result.info, auto = true)
            }
        } else {
            updateUi.value = UpdateUi.Idle
            if (result is AppUpdater.CheckResult.UpToDate) AppUpdater.clearCache(context)
        }
    }
    // Pasang senyap saat app ditinggalkan dari Beranda (tak diulang bila sudah pernah dicoba di proses ini).
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            val ready = updateUi.value as? UpdateUi.Ready
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && ready != null && !SilentInstaller.hasAttempted() &&
                safeToInstall() && AppUpdater.canInstall(context)
            ) {
                SilentInstaller.install(context, ready.apk, userInitiated = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // BUG FIX: this used to be a `when (screen)` that fully unmounted
    // ResizerScreen whenever Studio or Batch was open. Every `remember`-held
    // piece of state in ResizerScreen (picked video, aspect ratio,
    // resolution, quality, watermark, trim range, everything) lives only as
    // long as that composable stays in the composition — removing it from
    // the tree throws all of it away, so tapping Studio/Batch by accident
    // after carefully configuring an export reset the whole screen back to
    // "nothing picked yet" on return. It also meant an in-progress export's
    // coroutine (a child of ResizerScreen's own rememberCoroutineScope) got
    // cancelled if the screen was unmounted mid-export.
    //
    // Fix: ResizerScreen now stays permanently composed underneath, and
    // Studio/Batch are drawn as opaque full-screen overlays on top of it
    // when active — same visual result, but nothing underneath ever loses
    // its state or gets its coroutines torn down.
    // Batch 87: akar jank gulir/transisi di HP kelas menengah (Infinix) = HWUI TIDAK punya occlusion culling: Resizer (selalu
    // terkomposisi demi state) + Beranda + alat di atasnya digambar SEMUA, tiap frame, padahal hanya yang paling atas terlihat.
    // `settledScreen` tertinggal satu durasi transisi dari `screen`; layar di bawah overlay yang sudah menutup penuh tidak lagi
    // DIGAMBAR (tetap terkomposisi -> state/coroutine aman). Selama transisi dua layar digambar. Beranda juga bergeser paralaks
    // ke kiri + meredup (gaya push iOS) dan di-cache sebagai tekstur selama bergerak.
    // Daftar video disiapkan di latar sejak app dibuka, sehingga pemilih tampil tanpa menunggu.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(Unit) { prewarmVideoPicker(appContext) }

    var settledScreen by remember { mutableStateOf(screen) }
    LaunchedEffect(screen) {
        delay(IOS_PUSH_MS + 80L)
        settledScreen = screen
    }
    val resizerDrawn = screen == Screen.MAIN || settledScreen == Screen.MAIN
    val homeDrawn = !(screen == settledScreen && screen.isTool())
    // Batch 90: progres geser tiap alat (0..1) dimiliki di sini agar Beranda bisa paralaks mengikutinya (dibaca di fase gambar).
    val batchShown = remember { mutableFloatStateOf(0f) }
    val gifShown = remember { mutableFloatStateOf(0f) }
    val compressorShown = remember { mutableFloatStateOf(0f) }
    val studioShown = remember { mutableFloatStateOf(0f) }
    val logcatShown = remember { mutableFloatStateOf(0f) }
    val themeShown = remember { mutableFloatStateOf(0f) }
    val toolProgress = {
        maxOf(
            maxOf(maxOf(batchShown.floatValue, gifShown.floatValue), maxOf(compressorShown.floatValue, studioShown.floatValue)),
            maxOf(logcatShown.floatValue, themeShown.floatValue)
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        // Batch 103 (user: "tidak bisa long screenshot"): layar yang tak digambar (di bawah overlay) tetap terkomposisi, jadi kolom
        // gulirnya TETAP tampil di pohon semantics sebagai kandidat "scroll capture" Android (long screenshot) -> sistem bisa memilih
        // kolom Resizer/Beranda yang tersembunyi (hasil kosong/gagal) alih-alih layar yang terlihat. `clearAndSetSemantics` mengosongkan
        // semantics lapisan tersembunyi (kandidat hilang; TalkBack pun tak lagi membaca layar di balik overlay). State tak berubah.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent { if (resizerDrawn) drawContent() }
                .then(if (resizerDrawn) Modifier else Modifier.clearAndSetSemantics {})
        ) {
            ResizerScreen(
                onOpenHome = { screen = Screen.HOME },
                isForeground = screen == Screen.MAIN,
                prefill = prefill,
                onPrefillConsumed = { prefill = null },
                studioMessage = studioMessage,
                onStudioMessageShown = { studioMessage = null }
            )
        }
        // Batch 58: generic tool-grid dashboard, drawn as the front-most
        // overlay when screen == HOME (same "stays mounted underneath,
        // overlay on top" pattern as every other screen here) — the new
        // default landing page in front of ResizerScreen.
        // Batch 81: dulu `visible = screen == Screen.HOME` -> saat Beranda memudar ke Kompres/GIF/Batch/Riwayat, layar
        // Resizer (komposisi di bawahnya) sempat tampak menembus; sama sebaliknya saat kembali. Kini Beranda terus
        // tampil di bawah overlay alat mana pun dan hanya menghilang saat Resizer yang dibuka.
        AnimatedVisibility(
            visible = screen != Screen.MAIN,
            enter = fadeIn(tween(IOS_PUSH_MS, easing = IosPushEasing)),
            exit = fadeOut(tween(IOS_POP_MS, easing = IosPushEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (homeDrawn) {
                            drawContent()
                            val p = toolProgress()
                            if (p > 0f) drawRect(Color.Black.copy(alpha = 0.14f * p))
                        }
                    }
                    .graphicsLayer {
                        translationX = -size.width * 0.28f * toolProgress()
                    }
                    // Batch 103: Beranda yang tak digambar (tertutup alat) juga keluar dari semantics/kandidat scroll capture (lihat Resizer).
                    .then(if (homeDrawn) Modifier else Modifier.clearAndSetSemantics {})
            ) {
                HomeScreen(
                    update = updateUi,
                    onUpdateClick = {
                        when (updateUi.value) {
                            is UpdateUi.Idle -> checkForUpdate()
                            is UpdateUi.Checking -> Unit
                            is UpdateUi.Available, is UpdateUi.Downloading, is UpdateUi.Ready, is UpdateUi.Failed -> showUpdateDialog = true
                        }
                    },
                    onOpenResizer = { screen = Screen.MAIN },
                    onOpenCompressor = { screen = Screen.COMPRESSOR },
                    onOpenGif = { screen = Screen.GIF },
                    onOpenBatch = { screen = Screen.BATCH },
                    onOpenStudio = { screen = Screen.STUDIO },
                    onOpenLogcat = { screen = Screen.LOGCAT },
                    onOpenTheme = { screen = Screen.THEME }
                )
            }
        }
        PushScreen(visible = screen == Screen.THEME, shown = themeShown) {
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val options = remember(systemDark) {
                ThemePreference.entries.map { ThemeOption(it.name, themeLabel(it), styleFor(it, systemDark)) }
            }
            ThemeScreen(
                options = options,
                selectedKey = themePref.name,
                onSelect = { onThemePrefChange(ThemePreference.valueOf(it)) },
                onBack = { screen = Screen.HOME }
            )
        }
        // Batch 106: tab Logcat aplikasi sendiri (+ izin dump via Shizuku). Berkas LogcatScreen.kt.
        PushScreen(visible = screen == Screen.LOGCAT, shown = logcatShown) {
            LogcatScreen(onBack = { screen = Screen.HOME })
        }
        PushScreen(visible = screen == Screen.BATCH, shown = batchShown) {
            BatchScreen(
                onBack = { screen = Screen.HOME }
            )
        }
        PushScreen(visible = screen == Screen.GIF, shown = gifShown) {
            GifScreen(
                onBack = { screen = Screen.HOME },
                prefill = gifPrefill,
                onPrefillConsumed = { gifPrefill = null }
            )
        }
        PushScreen(visible = screen == Screen.COMPRESSOR, shown = compressorShown) {
            CompressorScreen(
                onBack = { screen = Screen.HOME },
                prefill = compressPrefill,
                onPrefillConsumed = { compressPrefill = null }
            )
        }
        PushScreen(visible = screen == Screen.STUDIO, shown = studioShown) {
            StudioScreen(
                onBack = { screen = Screen.HOME },
                // Batch 131: [uri] = video yang dibuka (hasil entri untuk pilihan RESULT_*, selain itu video sumber asli); sudah diperiksa
                // bisa diputar oleh StudioScreen. Tak satu pun cabang menulis ke berkas entri: ekspor berikutnya selalu berkas baru.
                onEditAgain = { entry, action, uri ->
                    when (action) {
                        ReeditAction.GIF_SAME -> {
                            // Jalur pengisi terpisah (lihat doc GifPrefill): entri GIF tak punya bidang khusus resize.
                            gifPrefill = GifPrefill(
                                uri = uri,
                                trimStartMs = entry.trimStartMs,
                                trimEndMs = entry.trimEndMs,
                                fps = entry.gifFps.takeIf { it > 0 } ?: 10,
                                targetWidth = entry.gifWidthPx.takeIf { it > 0 } ?: 360
                            )
                            screen = Screen.GIF
                        }
                        ReeditAction.SOURCE_GIF -> {
                            gifPrefill = GifPrefill(uri, entry.trimStartMs, entry.trimEndMs)
                            screen = Screen.GIF
                        }
                        ReeditAction.RESULT_GIF -> {
                            gifPrefill = GifPrefill(uri, 0L, 0L)
                            screen = Screen.GIF
                        }
                        ReeditAction.SOURCE_COMPRESS -> {
                            compressPrefill = CompressPrefill(uri, entry.trimStartMs, entry.trimEndMs)
                            screen = Screen.COMPRESSOR
                        }
                        ReeditAction.RESULT_COMPRESS -> {
                            compressPrefill = CompressPrefill(uri, 0L, 0L)
                            screen = Screen.COMPRESSOR
                        }
                        ReeditAction.SOURCE_RESIZE -> {
                            prefill = freshResizePrefill(uri, entry.trimStartMs, entry.trimEndMs)
                            screen = Screen.MAIN
                        }
                        ReeditAction.RESULT_RESIZE -> {
                            prefill = freshResizePrefill(uri, 0L, 0L)
                            screen = Screen.MAIN
                        }
                        ReeditAction.RESIZE_SAME -> {
                            prefill = PrefillSettings(
                                uri = uri,
                                aspectRatio = AspectRatioOption.ENTRIES.firstOrNull { it.name == entry.aspectRatioName } ?: AspectRatioOption.ORIGINAL,
                                resolution = ResolutionOption.ENTRIES.firstOrNull { it.name == entry.resolutionName } ?: ResolutionOption.ORIGINAL,
                                rotation = RotationOption.ENTRIES.firstOrNull { it.name == entry.rotationName } ?: RotationOption.NONE,
                                muteAudio = entry.muteAudio,
                                trimStartMs = entry.trimStartMs,
                                trimEndMs = entry.trimEndMs,
                                resizeMode = ResizeMode.ENTRIES.firstOrNull { it.name == entry.resizeModeName } ?: ResizeMode.CROP,
                                customWidth = entry.customWidth,
                                customHeight = entry.customHeight,
                                quality = QualityOption.ENTRIES.firstOrNull { it.name == entry.qualityName } ?: QualityOption.ORIGINAL,
                                customBitrateKbps = entry.customBitrateKbps,
                                watermarkUri = entry.watermarkUri?.let { Uri.parse(it) },
                                watermarkPosition = WatermarkPosition.ENTRIES.firstOrNull { it.name == entry.watermarkPositionName } ?: WatermarkPosition.BOTTOM_RIGHT,
                                watermarkOpacityPercent = entry.watermarkOpacityPercent,
                                watermarkScalePercent = entry.watermarkScalePercent,
                                captionText = entry.captionText,
                                captionPosition = WatermarkPosition.ENTRIES.firstOrNull { it.name == entry.captionPositionName } ?: WatermarkPosition.BOTTOM_RIGHT,
                                flip = FlipOption.ENTRIES.firstOrNull { it.name == entry.flipName } ?: FlipOption.NONE,
                                frameRate = FrameRateOption.ENTRIES.firstOrNull { it.name == entry.frameRateName } ?: FrameRateOption.ORIGINAL
                            )
                            screen = Screen.MAIN
                        }
                    }
                },
                onEditFailed = {
                    studioMessage = "Video sumber tidak lagi bisa diakses (mungkin sudah dihapus/dipindah)."
                    screen = Screen.MAIN
                }
            )
        }
    }
    if (showUpdateDialog) {
        UpdateDialog(
            stateHolder = updateUi,
            onHide = { showUpdateDialog = false },
            onDownload = { info ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                startDownload(info)
            },
            onInstall = { info, apk ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                installApk(info, apk)
            },
            onCancelDownload = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                downloadJob?.cancel()
            },
            onRetryCheck = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                checkForUpdate()
            }
        )
    }
}

// Batch 58: generic tool-grid dashboard — the standard "title bar + 2-column
// grid of tool cards" home layout used by most video-utility apps on the
// Play Store. Purely additive: it's a new front door drawn in front of the
// existing screens (see VideoResizerApp above); none of Resizer/Compressor/
// Batch/GIF/Studio's own internals change. Deliberately theme-agnostic (no
// glass gradient) so it reads as a plain, familiar dashboard in every theme.
/**
 * Batch 82: satu top bar untuk semua alat (judul = nama alat di kartu Beranda, tombol kembali + haptic seragam).
 * Dulu 4 TopAppBar inline dengan bobot/warna judul berbeda-beda.
 * Batch 102: [scrollState] (bila diberikan) membuat seretan vertikal di header ikut menggulir halaman. `reverseDirection = true`
 * WAJIB: `scrollable` mentah memakai delta jari apa adanya, padahal `ScrollState` memakai posisi gulir (kebalikannya), sama
 * seperti yang dipasang `verticalScroll` secara internal; tanpa itu gulir di header berlawanan arah dgn isi halaman.
 * Batch 117: [actions] (bawaan kosong) = slot aksi kanan header (dipakai tombol centang Video ke GIF).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolTopBar(
    title: String,
    onBack: () -> Unit,
    backDescription: String = "Kembali",
    scrollState: ScrollState? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    TopAppBar(
        modifier = if (scrollState != null) Modifier.scrollable(scrollState, Orientation.Vertical, reverseDirection = true) else Modifier,
        title = {
            // Batch 134: judul app bar bertinggi tetap -> dikecilkan sampai muat (FitText), tak pernah dipotong "…".
            FitText(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        navigationIcon = {
            DepthIconButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onBack() },
                size = 42.dp,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backDescription)
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

/**
 * Batch 82: Beranda bergaya "app premium" — judul besar + aksi bulat di kanan, SATU kartu hero (alat utama, lebar
 * penuh, gradien aksen app), lalu grid 2x2 alat lain dgn identitas warna sendiri (dulu 5 kartu sama rata -> baris
 * terakhir pincang 1 kartu). Update + Tema tetap di header (Batch 81).
 * Batch 93: grid kini 1 baris (Kompres + Riwayat); Video ke GIF + Ekspor Batch pindah ke [HomeHiddenGems] (baris lipat).
 */
@Composable
private fun HomeScreen(
    update: State<UpdateUi>,
    onUpdateClick: () -> Unit,
    onOpenResizer: () -> Unit,
    onOpenCompressor: () -> Unit,
    onOpenGif: () -> Unit,
    onOpenBatch: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenLogcat: () -> Unit,
    onOpenTheme: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "STUDIO VIDEO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 3.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Vidsize",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                HomeActionButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onUpdateClick() }) {
                    UpdateActionIcon(update.value)
                }
                Spacer(modifier = Modifier.width(8.dp))
                HomeActionButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpenTheme() }) {
                    Icon(Icons.Filled.Palette, contentDescription = "Tema")
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            HomeHeroCard(onClick = onOpenResizer)

            SectionRule("ALAT LAINNYA", modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeToolCard(
                    icon = Icons.Filled.Compress,
                    label = "Kompres Video",
                    desc = "Perkecil ukuran file",
                    accent = Color(0xFFFFB347),
                    signature = { drawCompressSignature(it) },
                    onClick = onOpenCompressor,
                    modifier = Modifier.weight(1f)
                )
                HomeToolCard(
                    icon = Icons.Filled.PhotoLibrary,
                    label = "Riwayat",
                    desc = "Lihat hasil ekspor sebelumnya",
                    accent = Color(0xFFA78BFA),
                    signature = { drawHistorySignature(it) },
                    onClick = onOpenStudio,
                    modifier = Modifier.weight(1f)
                )
            }
            // Batch 93: Video ke GIF + Ekspor Batch jarang dipakai -> bukan kartu besar lagi, melainkan "permata tersembunyi" berlipat.
            HomeHiddenGems(onOpenGif = onOpenGif, onOpenBatch = onOpenBatch, onOpenLogcat = onOpenLogcat)
        }
    }
}

/**
 * Batch 93: "permata tersembunyi" — alat yang jarang dipakai (Video ke GIF, Ekspor Batch) tidak lagi jadi kartu besar di grid
 * Beranda, melainkan satu baris tipis berlipat (tertutup default; [expanded] `rememberSaveable` -> tahan rotasi) yang membuka dua
 * baris ringkas. Tujuan jalur utama Beranda bersih, alatnya tetap sekali-ketuk-dua dari Beranda. Sengaja datar (tanpa
 * [DepthCard]/bayangan) agar murah digambar dan terbaca sebagai sekunder. Rute `Screen.GIF`/`Screen.BATCH` tak berubah.
 */
@Composable
private fun HomeHiddenGems(onOpenGif: () -> Unit, onOpenBatch: () -> Unit, onOpenLogcat: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, animationSpec = tween(220), label = "gemChevron")
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = themedShape(RoundedCornerShape(18.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            // Dasar nyaris opak supaya ornamen latar tak menembus teks.
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .border(BorderStroke(1.dp, muted.copy(alpha = 0.18f)), shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = if (expanded) "Tutup permata tersembunyi" else "Buka permata tersembunyi",
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    expanded = !expanded
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Permata tersembunyi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Alat yang jarang dipakai",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
        ) {
            Column(
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HomeGemRow(
                    icon = Icons.Filled.Gif,
                    label = "Video ke GIF",
                    desc = "Ekspor potongan video jadi GIF",
                    accent = Color(0xFFFF6FA5),
                    onClick = onOpenGif
                )
                HomeGemRow(
                    icon = Icons.Filled.Layers,
                    label = "Ekspor Batch",
                    desc = "Proses banyak video sekaligus",
                    accent = Color(0xFF3DD6C0),
                    onClick = onOpenBatch
                )
                HomeGemRow(
                    icon = Icons.Filled.BugReport,
                    label = "Logcat Aplikasi",
                    desc = "Log app sendiri + dump via Shizuku",
                    accent = Color(0xFF8AB4F8),
                    onClick = onOpenLogcat
                )
            }
        }
    }
}

/** Baris ringkas satu "permata tersembunyi" (ubin ikon beraksen tipis + judul + deskripsi + panah); tinggi >= 56dp (target sentuh aman). */
@Composable
private fun HomeGemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    desc: String,
    accent: Color,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // Aksen dipekatkan di tema terang (sama dgn HomeToolCard) supaya ikon tetap terbaca.
    // Batch 94: tema Burgundy Old Money = ikon alat seragam emas tema (aksen pink/teal/ungu per-alat merusak kesan klasik).
    // Batch 156: Cosmic Dusk (slot COSMIC_ORANGE) juga seragam (ungu nebula tema) supaya palet senja tetap padu.
    // Batch 155: Nocturnal Mangrove (slot MIDNIGHT_FOREST) juga seragam (teal tema) supaya palet muara tetap padu.
    val tint = when {
        LocalThemeStyle.current == AppThemeStyle.BURGUNDY_OLD_MONEY || LocalThemeStyle.current == AppThemeStyle.COSMIC_ORANGE ||
            LocalThemeStyle.current == AppThemeStyle.MIDNIGHT_FOREST || LocalThemeStyle.current == AppThemeStyle.MIDNIGHT_NEON ->
            MaterialTheme.colorScheme.primary
        MaterialTheme.colorScheme.background.luminance() > 0.5f -> lerp(accent, Color.Black, 0.30f)
        else -> accent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(themedShape(RoundedCornerShape(14.dp)))
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(themedShape(RoundedCornerShape(11.dp)))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = muted,
            modifier = Modifier.size(16.dp)
        )
    }
}

/** Tombol aksi bulat di header Beranda (Update/Tema). */
@Composable
private fun HomeActionButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    DepthIconButton(onClick = onClick, content = content)
}

/** Ikon aksi Update sesuai status: ring (cek/unduh), lencana (ada update/siap pasang/gagal), atau ikon biasa. */
@Composable
private fun UpdateActionIcon(u: UpdateUi) {
    when (u) {
        is UpdateUi.Checking -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        is UpdateUi.Downloading -> if (u.progress >= 0f) {
            CircularProgressIndicator(progress = { u.progress }, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        is UpdateUi.Available, is UpdateUi.Ready -> BadgedBox(badge = { Badge() }) {
            Icon(Icons.Filled.SystemUpdate, contentDescription = "Update tersedia")
        }
        is UpdateUi.Failed -> BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.error) }) {
            Icon(Icons.Filled.SystemUpdate, contentDescription = "Update bermasalah")
        }
        is UpdateUi.Idle -> Icon(Icons.Filled.SystemUpdate, contentDescription = "Cek update")
    }
}

/**
 * Batch 81: dialog update tingkat-aplikasi. Catatan rilis TETAP tampil di semua status (dulu diganti bilah unduhan
 * begitu unduhan mulai). Menutup dialog/gestur kembali hanya MENYEMBUNYIKAN — unduhan jalan terus dan status tetap di
 * ikon Beranda; pembatalan unduhan hanya lewat tombol "Batalkan unduhan". Status [UpdateUi.Ready] tinggal memasang
 * (APK dipakai dari cache), jadi pemasang yang dibatalkan/layar izin tak lagi memaksa unduh dari 0%.
 */
@Composable
private fun UpdateDialog(
    stateHolder: State<UpdateUi>,
    onHide: () -> Unit,
    onDownload: (AppUpdater.UpdateInfo) -> Unit,
    onInstall: (AppUpdater.UpdateInfo, File) -> Unit,
    onCancelDownload: () -> Unit,
    onRetryCheck: () -> Unit
) {
    val state = stateHolder.value
    if (state is UpdateUi.Idle || state is UpdateUi.Checking) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val info: AppUpdater.UpdateInfo? = when (state) {
        is UpdateUi.Available -> state.info
        is UpdateUi.Downloading -> state.info
        is UpdateUi.Ready -> state.info
        is UpdateUi.Failed -> state.info
        else -> null
    }
    AlertDialog(
        onDismissRequest = onHide,
        title = { Text(if (info != null) "Update tersedia: ${info.tagName}" else "Cek update gagal") },
        text = {
            Column {
                if (info != null && info.releaseNotes.isNotBlank()) {
                    Column(modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                        Text(info.releaseNotes)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                when (state) {
                    is UpdateUi.Downloading -> {
                        if (state.progress < 0f) {
                            Text("Mengunduh…")
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else {
                            Text("Mengunduh… ${(state.progress * 100).toInt()}%")
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    is UpdateUi.Ready -> {
                        Text(
                            "Unduhan selesai. Pemasangan menutup Vidsize; buka lagi setelahnya. " +
                                "Bila dibiarkan, dipasang otomatis saat Vidsize ditinggalkan dari Beranda."
                        )
                        val installError by SilentInstaller.failure.collectAsStateWithLifecycle()
                        installError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (!AppUpdater.canInstall(context)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Bila diminta, izinkan Vidsize memasang aplikasi, lalu kembali ke sini dan ketuk Pasang sekarang.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    is UpdateUi.Failed -> Text(state.message, color = MaterialTheme.colorScheme.error)
                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (state) {
                is UpdateUi.Available -> ReliefTextButton(onClick = { onDownload(state.info) }) { Text("Unduh & Pasang") }
                is UpdateUi.Downloading -> ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHide()
                }) { Text("Sembunyikan") }
                is UpdateUi.Ready -> ReliefTextButton(onClick = { onInstall(state.info, state.apk) }) { Text("Pasang sekarang") }
                is UpdateUi.Failed -> {
                    val retryInfo = state.info
                    ReliefTextButton(onClick = { if (retryInfo != null) onDownload(retryInfo) else onRetryCheck() }) { Text("Coba lagi") }
                }
                else -> Unit
            }
        },
        dismissButton = {
            when (state) {
                is UpdateUi.Downloading -> ReliefTextButton(onClick = onCancelDownload) {
                    Text("Batalkan unduhan", color = MaterialTheme.colorScheme.error)
                }
                is UpdateUi.Available, is UpdateUi.Ready -> ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHide()
                }) { Text("Nanti") }
                is UpdateUi.Failed -> ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHide()
                }) { Text("Tutup") }
                else -> Unit
            }
        }
    )
}

/** Kartu hero Beranda: alat utama (Resize / Edit Video), lebar penuh, gradien aksen app (sama dgn tombol CTA). */
@Composable
private fun HomeHeroCard(onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, animationSpec = spring(), label = "heroScale")
    val style = LocalThemeStyle.current
    val onAccent = accentContent()
    // Batch 83: hero = kartu TIMBUL (bayangan ganda) berisi gradien aksen + seni dekoratif khas tema (drawHeroArt);
    // warna teks = onPrimary tema (gelap di aksen terang seperti cyan Neon) -> kontras terjamin di semua tema.
    DepthCard(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        interactionSource = interaction,
        pressOverlay = true,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(26.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(accentGradient())
                .drawBehind { drawHeroArt(style) }
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                RatioStrip(color = onAccent)
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    "Resize / Edit Video",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onAccent
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Ukuran, rasio, trim, watermark, dan teks dalam satu alur",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onAccent.copy(alpha = 0.88f)
                )
                Spacer(modifier = Modifier.height(18.dp))
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(onAccent.copy(alpha = 0.30f)))
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Buka editor",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = onAccent,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Kartu alat sekunder: permukaan kaca + garis tepi tipis, ubin ikon berwarna aksen alat, efek tekan (skala pegas). */
@Composable
private fun HomeToolCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    desc: String,
    accent: Color,
    signature: DrawScope.(Color) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, animationSpec = spring(), label = "toolCardScale")
    // Aksen alat dipekatkan di tema terang supaya ikon tetap terbaca di atas badan kartu yang terang.
    // Batch 94: tema Burgundy Old Money = ikon alat seragam emas tema (aksen pink/teal/ungu per-alat merusak kesan klasik).
    val tint = when {
        LocalThemeStyle.current == AppThemeStyle.BURGUNDY_OLD_MONEY || LocalThemeStyle.current == AppThemeStyle.COSMIC_ORANGE ||
            LocalThemeStyle.current == AppThemeStyle.MIDNIGHT_FOREST || LocalThemeStyle.current == AppThemeStyle.MIDNIGHT_NEON ->
            MaterialTheme.colorScheme.primary
        MaterialTheme.colorScheme.background.luminance() > 0.5f -> lerp(accent, Color.Black, 0.30f)
        else -> accent
    }
    // Batch 83: kartu TIMBUL; ubin ikon = lekuk CEKUNG di dalam kartu (timbul > cekung = hierarki kedalaman).
    DepthCard(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        interactionSource = interaction,
        modifier = modifier
            .height(152.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                DepthWell(modifier = Modifier.size(46.dp), shape = RoundedCornerShape(15.dp)) {
                    Icon(icon, contentDescription = null, tint = tint)
                }
                Spacer(modifier = Modifier.weight(1f))
                Box(modifier = Modifier.size(width = 40.dp, height = 28.dp).drawBehind { signature(tint) })
            }
            Column {
                // Batch 134: kartu bertinggi tetap (152dp) -> FitText (kecilkan sampai muat), bukan potong "…".
                FitText(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                FitText(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ResizerScreen(
    onOpenHome: () -> Unit,
    isForeground: Boolean,
    prefill: PrefillSettings?,
    onPrefillConsumed: () -> Unit,
    studioMessage: String?,
    onStudioMessageShown: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Batch 81: state + dialog updater (dulu di sini, Batch 21) dipindah ke `VideoResizerApp`/`UpdateDialog` agar bisa
    // diakses dari Beranda; layar ini kini hanya mengurus alat Resize.
    var selectedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    // PERF: mutableStateOf<Long/Int>() boxes every value on write. These are
    // read constantly (every OptionSection, the trim math, the resize
    // button) across a screen with high recomposition churn from dragging,
    // so the specialized mutableLongStateOf/mutableIntStateOf primitives
    // (which store an unboxed long/int under the hood) avoid that per-write
    // allocation.
    var durationMs by rememberSaveable { mutableLongStateOf(0L) }
    var sourceWidth by rememberSaveable { mutableIntStateOf(0) }
    var sourceHeight by rememberSaveable { mutableIntStateOf(0) }
    var aspectRatio by rememberSaveable { mutableStateOf(AspectRatioOption.ORIGINAL) }
    var resolution by rememberSaveable { mutableStateOf(ResolutionOption.ORIGINAL) }
    var resizeMode by rememberSaveable { mutableStateOf(ResizeMode.CROP) }
    var rotation by rememberSaveable { mutableStateOf(RotationOption.NONE) }
    // Flip/frame-rate: independent output-transform controls alongside
    // rotation. Kept as separate state (not folded into `rotation`) since
    // flip and rotation compose freely and the UI offers them as two
    // separate chip rows.
    var flip by rememberSaveable { mutableStateOf(FlipOption.NONE) }
    var frameRate by rememberSaveable { mutableStateOf(FrameRateOption.ORIGINAL) }
    var muteAudio by rememberSaveable { mutableStateOf(false) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var isProcessing by remember { mutableStateOf(false) }
    // UX FIX: "Processing…" used to be an indefinite spinner with no
    // feedback at all — exportProgress now drives a real percentage, and
    // activeTransformer lets the Cancel button actually stop a running
    // export instead of leaving the user stuck watching a spinner with no
    // way out.
    var exportProgress by remember { mutableIntStateOf(0) }
    var activeTransformer by remember { mutableStateOf<androidx.media3.transformer.Transformer?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    // Gallery integration: the public content:// Uri PublicMovieExporter
    // published the last export to, so "Buka di Galeri" can open it
    // directly instead of only offering the generic Share sheet.
    var galleryUri by remember { mutableStateOf<Uri?>(null) }
    // Before/after comparison: a frame from the exported result, decoded
    // from the same thumbnail file already generated for Studio history —
    // no extra extraction pass, just displayed once more here. The "before"
    // side reuses a frame already sitting in `filmstrip` (extracted from
    // the *source* video for the trim scrubber), so this whole feature
    // adds zero additional video-decoding work over what already happens.
    var resultThumbnailFile by remember { mutableStateOf<File?>(null) }
    var resultThumbnailBitmap by remember { mutableStateOf<Bitmap?>(null) }
    // Batch 44 (Prioritas 5): this used to decodeFile() at FULL output
    // resolution (up to ~8MB as an ARGB_8888 Bitmap for a 1080p export)
    // just to show it in the small before/after preview column below —
    // now downsampled to what that preview actually needs, which alone
    // cuts the allocation by roughly an order of magnitude. Deliberately
    // NOT also calling .recycle() on the previous bitmap here (unlike
    // StudioEntryCard's onDispose below, which is safe because that row
    // has actually left composition) — this state can still be actively
    // on-screen the instant this LaunchedEffect reassigns it, and
    // recycling a Bitmap while Compose might still be mid-draw with the
    // old reference risks a hard crash for marginal benefit now that the
    // decode itself is already small.
    LaunchedEffect(resultThumbnailFile) {
        val file = resultThumbnailFile
        resultThumbnailBitmap = if (file != null && file.exists()) {
            withContext(Dispatchers.IO) {
                runCatching { decodeSampledBitmapFromFile(file.absolutePath, 480) }.getOrNull()
            }
        } else {
            null
        }
    }
    var showCustomResDialog by remember { mutableStateOf(false) }
    var customWidth by rememberSaveable { mutableStateOf<Int?>(null) }
    var customHeight by rememberSaveable { mutableStateOf<Int?>(null) }
    // Quality/bitrate control: lets the user trade file size vs visual
    // quality instead of resolution being the only size lever, plus a live
    // "Perkiraan ukuran" estimate before committing to an export.
    var quality by rememberSaveable { mutableStateOf(QualityOption.ORIGINAL) }
    var showCustomBitrateDialog by remember { mutableStateOf(false) }
    var customBitrateKbps by rememberSaveable { mutableStateOf<Int?>(null) }
    // "Ukuran target (MB)" — an alternate entry point into the same
    // quality=CUSTOM/customBitrateKbps fields above rather than a separate
    // ResizeRequest field: the dialog below just solves MB -> kbps via
    // VideoResizer.requiredBitrateKbpsForTargetSize and writes the result
    // into the existing customBitrateKbps state, so the export pipeline
    // needs no separate "target size" code path at all.
    var showTargetSizeDialog by remember { mutableStateOf(false) }
    var filmstrip by remember(selectedUri, durationMs) { mutableStateOf<List<Bitmap>>(emptyList()) }
    // Watermark/logo overlay — a still image, drawn in a fixed corner at a
    // fixed opacity/size for the whole clip. watermarkUri null = no watermark.
    var watermarkUri by remember { mutableStateOf<Uri?>(null) }
    var watermarkPosition by rememberSaveable { mutableStateOf(WatermarkPosition.BOTTOM_RIGHT) }
    var watermarkOpacityPercent by rememberSaveable { mutableFloatStateOf(70f) }
    var watermarkScalePercent by rememberSaveable { mutableFloatStateOf(18f) }
    // Caption overlay — short burned-in text, same fixed-position idea as
    // the watermark above but rendered from typed text instead of a picked
    // image. captionText blank = no caption.
    var captionText by rememberSaveable { mutableStateOf("") }
    var captionPosition by rememberSaveable { mutableStateOf(WatermarkPosition.BOTTOM_RIGHT) }
    // One-tap "export for TikTok/IG/YouTube" preset. Selecting one just sets
    // aspect/resolution/quality to matching values below — it's a shortcut,
    // not a separate code path, so it stays in sync with manual overrides:
    // touching resolution/quality manually afterward silently clears it.
    var selectedSocialPreset by rememberSaveable { mutableStateOf<SocialPreset?>(null) }
    // Tab aktif panel setting (Preset/Ukuran/Kualitas/Overlay/Lainnya) — lihat
    // ResizerSettingsTab. Reset ke PRESET tiap video baru dipilih supaya tab
    // yang tersisa terbuka dari sesi sebelumnya tidak nyangkut.
    var selectedSettingsTab by rememberSaveable { mutableStateOf(ResizerSettingsTab.PRESET) }
    // Progress speed/ETA: derived purely from the existing percentage feed
    // (see VideoResizer.resize's poll loop) plus a wall-clock start time, no
    // new Media3 API surface needed — elapsed/percent*(100-percent) is the
    // same rough estimator most download/export UIs use.
    var exportStartTimeMs by remember { mutableLongStateOf(0L) }
    var exportEtaSeconds by remember { mutableStateOf<Int?>(null) }
    // UX FIX: "Ganti video" used to swap the source instantly, silently
    // discarding whatever aspect ratio / resolution / trim / rotation the
    // user had already picked. This gates that action behind a confirmation
    // whenever there's actually something to lose.
    var showChangeVideoConfirm by remember { mutableStateOf(false) }
    // Batch 13: drives the custom in-app VideoPickerScreen overlay (see that
    // file) — replaces the OS Photo Picker as this screen's video-selection
    // entry point. A plain boolean overlay flag, same convention as every
    // other show*Dialog/showChangeVideoConfirm state in this composable.
    var showVideoPicker by remember { mutableStateOf(false) }
    val hasCustomizedSettings by remember {
        derivedStateOf {
            aspectRatio != AspectRatioOption.ORIGINAL ||
                resolution != ResolutionOption.ORIGINAL ||
                resizeMode != ResizeMode.CROP ||
                rotation != RotationOption.NONE ||
                flip != FlipOption.NONE ||
                frameRate != FrameRateOption.ORIGINAL ||
                muteAudio ||
                trimRange != 0f..1f ||
                quality != QualityOption.ORIGINAL ||
                watermarkUri != null
        }
    }

    // PERF: MediaMetadataRetriever.setDataSource() + extractMetadata() are
    // blocking disk/codec I/O. This used to run directly on the caller's
    // thread — fine from inside a LaunchedEffect coroutine (still Main
    // dispatcher, so still janky), but the video-picker callback below
    // called it as a *plain* synchronous function straight on the UI
    // thread, freezing the app for the full duration of metadata
    // extraction on every single video pick. Wrapping in
    // withContext(Dispatchers.IO) moves the blocking work off Main; only
    // the tiny state-assignment lambda passed to onLoaded/onFailed needs to
    // run back on Main, which callers already do implicitly by mutating
    // Compose state from a Main-dispatched coroutine.
    suspend fun loadVideoMetadata(uri: Uri, onLoaded: (Long, Int, Int) -> Unit, onFailed: () -> Unit) {
        val result = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                if (d <= 0) null else Triple(d, w, h)
            } catch (_: Exception) {
                null
            } finally {
                retriever.release()
            }
        }
        if (result != null) {
            onLoaded(result.first, result.second, result.third)
        } else {
            onFailed()
        }
    }

    // Extract filmstrip thumbnails off the main thread whenever a new video is loaded.
    LaunchedEffect(selectedUri, durationMs) {
        val uri = selectedUri
        if (uri != null) {
            FilmstripExtractor.stream(context, uri, durationMs, FILMSTRIP_FRAMES).collect { filmstrip = it }
        }
    }

    // Apply settings coming back from Studio's "Edit ulang", once.
    LaunchedEffect(prefill) {
        val p = prefill ?: return@LaunchedEffect
        loadVideoMetadata(
            p.uri,
            onLoaded = { d, w, h ->
                selectedUri = p.uri
                durationMs = d
                sourceWidth = w
                sourceHeight = h
                aspectRatio = p.aspectRatio
                resolution = p.resolution
                rotation = p.rotation
                flip = p.flip
                frameRate = p.frameRate
                muteAudio = p.muteAudio
                resizeMode = p.resizeMode
                customWidth = p.customWidth
                customHeight = p.customHeight
                quality = p.quality
                customBitrateKbps = p.customBitrateKbps
                watermarkUri = p.watermarkUri
                watermarkPosition = p.watermarkPosition
                watermarkOpacityPercent = p.watermarkOpacityPercent.toFloat()
                watermarkScalePercent = p.watermarkScalePercent.toFloat()
                captionText = p.captionText ?: ""
                captionPosition = p.captionPosition
                selectedSocialPreset = null
                selectedSettingsTab = ResizerSettingsTab.PRESET
                trimRange = prefillTrimRange(p.trimStartMs, p.trimEndMs, d)
                resultMessage = null
                outputFile = null
                galleryUri = null
                resultThumbnailFile = null
            },
            onFailed = { resultMessage = "Video sumber tidak lagi bisa diakses (mungkin sudah dihapus/dipindah)." }
        )
        onPrefillConsumed()
    }

    LaunchedEffect(studioMessage) {
        if (studioMessage != null) {
            resultMessage = studioMessage
            onStudioMessageShown()
        }
    }

    // Batch 82: hasil/pesan ekspor muncul di atas pengaturan -> gulir ke atas agar langsung terlihat (tombol Resize
    // kini di dok tetap, jadi pengguna bisa sedang berada di bagian mana pun dari daftar pengaturan).
    val resizerScrollState = rememberScrollState()
    LaunchedEffect(resultMessage) {
        if (resultMessage != null) resizerScrollState.animateScrollTo(0)
    }

    var pendingRequest by remember { mutableStateOf<ResizeRequest?>(null) }
    var pendingThumbnailFile by remember { mutableStateOf<File?>(null) }

    // BUG FIX: this used to call notificationPermissionLauncher.launch(...)
    // on every single export, forever, as long as the permission wasn't
    // granted — so denying it once (or just not touching the system
    // dialog fast enough) meant it popped up again on every subsequent
    // export with no way to make it stop. Android's own guidance is to ask
    // at most once and respect the answer either way; the actual
    // foreground-service protection this permission enables doesn't
    // require it to be granted, so there's nothing lost by not re-asking.
    // "Asked before" is persisted in SharedPreferences so it survives
    // process death too, not just this composable's lifetime.
    val appPrefs = remember { context.getSharedPreferences("video_resizer_prefs", android.content.Context.MODE_PRIVATE) }

    // Best-effort: ask for POST_NOTIFICATIONS once so the export progress
    // notification can actually show on API 33+. Not gating anything on
    // the result — the foreground-service protection against background
    // kills works regardless of whether the notification is visible.
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* no-op either way */ }

    // Shared entry point for actually kicking off an export — used both
    // right after the button tap and after a storage-permission grant, so
    // progress/cancel wiring only lives in one place.
    fun startResize(request: ResizeRequest, thumbnailFile: File?) {
        exportProgress = 0
        exportEtaSeconds = null
        exportStartTimeMs = System.currentTimeMillis()

        // FIX: keep this process alive at foreground priority for the
        // duration of the export — see ExportForegroundService for why.
        ExportForegroundService.start(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            !appPrefs.getBoolean("notif_permission_asked", false)
        ) {
            appPrefs.edit().putBoolean("notif_permission_asked", true).apply()
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        activeTransformer = runResize(
            context, scope, request, thumbnailFile,
            onProgress = { percent ->
                exportProgress = percent
                // Rough ETA from elapsed-time / percent-so-far — no extra
                // Media3 API needed, and skipped below ~5% where the ratio
                // is too noisy to be worth showing.
                if (percent >= 5) {
                    val elapsedMs = System.currentTimeMillis() - exportStartTimeMs
                    exportEtaSeconds = ((elapsedMs.toDouble() / percent) * (100 - percent) / 1000.0).roundToInt().coerceAtLeast(0)
                }
                ExportForegroundService.updateProgress(context, percent)
            }
        ) { message, resultFile, resultGalleryUri ->
            isProcessing = false
            activeTransformer = null
            exportProgress = 0
            exportEtaSeconds = null
            resultMessage = message
            outputFile = resultFile
            galleryUri = resultGalleryUri
            // Only set once the export has actually finished — the file
            // this points to doesn't exist on disk until runResize's
            // success path writes it, and resultThumbnailFile changing is
            // what triggers the decode effect, so setting it any earlier
            // would fire that decode against a file that isn't there yet.
            resultThumbnailFile = if (resultFile != null) thumbnailFile else null
            ExportForegroundService.stop(context)
        }
    }

    // UX FIX: Cancel button. Previously, once "Resize video" was tapped
    // there was no way back — a novice who picked a huge resolution by
    // mistake had to just wait it out or force-close the app. Cancelling
    // stops the Transformer and cleans up the partial output file so it
    // doesn't linger in cache taking up space.
    fun cancelResize() {
        activeTransformer?.cancel()
        activeTransformer = null
        isProcessing = false
        exportProgress = 0
        exportEtaSeconds = null
        resultMessage = "Proses dibatalkan."
        ExportForegroundService.stop(context)
    }

    // UX FIX: pressing system back while isProcessing == true used to just
    // exit the screen/app with zero warning, abandoning a running export
    // (Transformer keeps a MediaCodec session alive — quitting the Activity
    // doesn't cleanly finish it, it just orphans it). This intercepts back
    // during export and asks first instead of losing work silently.
    var showExitWhileProcessingConfirm by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = isProcessing) {
        showExitWhileProcessingConfirm = true
    }
    if (showExitWhileProcessingConfirm) {
        AlertDialog(
            onDismissRequest = { showExitWhileProcessingConfirm = false },
            title = { Text("Batalkan proses?") },
            text = { Text("Video sedang diproses. Keluar sekarang akan menghentikan dan membatalkan proses ini.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showExitWhileProcessingConfirm = false
                    cancelResize()
                }) { Text("Batalkan proses", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showExitWhileProcessingConfirm = false }) { Text("Tetap di sini") }
            }
        )
    }

    val storagePermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val request = pendingRequest
        val thumbFile = pendingThumbnailFile
        pendingRequest = null
        pendingThumbnailFile = null
        if (granted && request != null) {
            startResize(request, thumbFile)
        } else if (request != null) {
            isProcessing = false
            resultMessage = "Izin penyimpanan diperlukan untuk menyimpan video ke galeri."
        }
    }

    // Batch 13: the video Uri arrives from VideoPickerScreen (in-app,
    // MediaStore-backed) now instead of the OS Photo Picker, but everything
    // downstream of "we have a Uri" is unchanged — same metadata load, same
    // reset-on-new-video behavior. content:// Uris queried straight from
    // MediaStore are readable app-wide as long as READ_MEDIA_VIDEO /
    // READ_EXTERNAL_STORAGE is granted (which VideoPickerScreen itself
    // checks before it ever lists anything), so unlike the old Photo-Picker
    // grant this doesn't need a persistable-permission dance — the
    // runCatching call below is a harmless no-op for this Uri type, kept
    // only so a re-share of a document-provider Uri (e.g. via "Edit ulang"
    // on very old history entries) still gets the same best-effort attempt.
    fun handlePickedVideo(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        resultMessage = null
        outputFile = null
        galleryUri = null
        resultThumbnailFile = null
        customWidth = null
        customHeight = null
        selectedSettingsTab = ResizerSettingsTab.PRESET
        scope.launch {
            loadVideoMetadata(
                uri,
                onLoaded = { d, w, h ->
                    selectedUri = uri
                    durationMs = d
                    sourceWidth = w
                    sourceHeight = h
                    trimRange = 0f..1f
                },
                onFailed = {
                    durationMs = 0L
                    selectedUri = null
                    resultMessage = "Video ini tidak bisa dibaca (mungkin format tidak didukung atau file rusak). Coba pilih video lain."
                }
            )
        }
    }

    // Watermark logo picker — same Photo Picker mechanism as the video
    // picker, scoped to images only. Subject to the same one-shot,
    // generally-non-persistable grant caveat as the source video (see
    // README): works reliably within the same app session.
    val pickWatermarkLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            watermarkUri = uri
        }
    }

    if (showChangeVideoConfirm) {
        AlertDialog(
            onDismissRequest = { showChangeVideoConfirm = false },
            title = { Text("Ganti video?") },
            text = { Text("Memilih video lain akan mereset area potong (trim) dan pengaturan resolusi custom yang sudah kamu atur untuk video ini.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showChangeVideoConfirm = false
                    showVideoPicker = true
                }) { Text("Ganti video") }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showChangeVideoConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (showCustomResDialog) {
        CustomResolutionDialog(
            initialWidth = customWidth ?: sourceWidth,
            initialHeight = customHeight ?: sourceHeight,
            onDismiss = { showCustomResDialog = false },
            onSave = { w, h ->
                customWidth = w
                customHeight = h
                resolution = ResolutionOption.CUSTOM
                showCustomResDialog = false
            }
        )
    }

    if (showCustomBitrateDialog) {
        CustomBitrateDialog(
            initialKbps = customBitrateKbps,
            onDismiss = { showCustomBitrateDialog = false },
            onSave = { kbps ->
                customBitrateKbps = kbps
                quality = QualityOption.CUSTOM
                showCustomBitrateDialog = false
            }
        )
    }

    if (showTargetSizeDialog) {
        TargetSizeDialog(
            durationMs = (trimRange.endInclusive * durationMs).toLong() - (trimRange.start * durationMs).toLong(),
            muteAudio = muteAudio,
            onDismiss = { showTargetSizeDialog = false },
            onSave = { kbps ->
                customBitrateKbps = kbps
                quality = QualityOption.CUSTOM
                showTargetSizeDialog = false
            }
        )
    }

    // Batch 13: wraps the existing Scaffold so VideoPickerScreen can be
    // drawn as an opaque full-screen overlay on top of it — same "stays
    // composed underneath, overlay drawn on top" pattern VideoResizerApp
    // already uses for Studio/Batch/GIF, so nothing about ResizerScreen's
    // own state gets torn down while the picker is open.
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        topBar = {
            // Batch 101 (user: "scroll hanya bisa diakses di area tertentu"): menyeret di HEADER dan DOK ikut menggulir halaman
            // (state yang sama dgn kolom isi). Batch 102 (user: "gulir belum seluruhnya merespon"): Batch 101 memasang `scrollable`
            // TANPA `reverseDirection = true` -> seretan di header/dok menggulir BERLAWANAN arah; kini diperbaiki (lihat ToolTopBar).
            ToolTopBar(
                title = "Resize / Edit Video",
                onBack = onOpenHome,
                backDescription = "Kembali ke beranda",
                scrollState = resizerScrollState
            )
        },
        // Batch 82: aksi utama (Resize / progres) kini DOK TETAP di bawah — dulu ujung kolom gulir sehingga harus
        // menggulir lewat semua pengaturan untuk mengekspor, dan progres hilang dari layar saat menggulir ke atas.
        bottomBar = {
            if (selectedUri != null && durationMs > 0) {
                val startMs = (trimRange.start * durationMs).toLong()
                val endMs = (trimRange.endInclusive * durationMs).toLong()
                // Batch 83: dok = panel TIMBUL mengambang (bukan Surface datar + bayangan Material).
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollable(resizerScrollState, Orientation.Vertical, reverseDirection = true)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .depthRaised(LocalDepthSpec.current, RoundedCornerShape(26.dp), DepthSize.MEDIUM)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                        if (isProcessing) {
                            // UX FIX: real percentage instead of an indefinite
                            // spinner, plus a way out. Elapsed/ETA below is derived
                            // purely from the percentage feed (see startResize) —
                            // it needs no extra Media3 progress API.
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                DepthProgressBar(
                                    progress = { exportProgress / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                // Batch 132 (user: tombol "Batalkan" terpecah jadi "Batal/kan"): teks persen dulu memakan SELURUH lebar baris
                                // (SpaceBetween tanpa bobot) sehingga tombol terjepit ke lebar minimum dan labelnya membungkus. Kini teks
                                // berbobot 1 (boleh 2 baris) dan label tombol tak pernah membungkus.
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Memproses video… $exportProgress%",
                                        color = MaterialTheme.colorScheme.onBackground,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReliefOutlinedButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); cancelResize() }) {
                                        Text("Batalkan", maxLines = 1, softWrap = false)
                                    }
                                }
                                val eta = exportEtaSeconds
                                Text(
                                    if (eta != null) {
                                        "Perkiraan sisa waktu: ~${eta}s • hardware encoder perangkat"
                                    } else {
                                        "Menghitung perkiraan waktu… • hardware encoder perangkat"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val canResize = endMs > startMs
                            val ctaSpec = LocalDepthSpec.current
                            val ctaShape = themedShape(RoundedCornerShape(14.dp))
                            // Batch 83: aktif = tombol TIMBUL bergradien aksen; nonaktif = LEKUK cekung (tak bisa ditekan).
                            val ctaBrush = if (canResize) accentGradient() else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            val ctaContentColor = if (canResize) accentContent() else MaterialTheme.colorScheme.onSurfaceVariant
                            // Batch 101 (user: tombol "Resize video" hanya riak, tanpa cekung saat ditekan/ditahan): gradien aksen OPAK
                            // menutup badan timbul yang digambar di belakangnya dan `pressed` tak pernah dipasang. Kini progres tekan
                            // (sentuhan langsung, secepat skala tekan) menarik bayangan dalam + bibir + pudar gelap DI ATAS gradien.
                            val ctaSource = remember { MutableInteractionSource() }
                            val ctaPress = rememberDepthPress(ctaSource)
                            val ratioText = if (aspectRatio == AspectRatioOption.ORIGINAL) "Rasio asli" else "Rasio ${aspectRatio.label}"
                            val sizeText = when {
                                resolution == ResolutionOption.ORIGINAL -> "resolusi asli"
                                resolution == ResolutionOption.CUSTOM && customWidth != null && customHeight != null -> "${customWidth}×${customHeight}"
                                else -> resolution.label
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SummaryLine("Potongan ${formatSeconds(endMs - startMs)}", "$ratioText · $sizeText")
                            Button(
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent),
                                elevation = null,
                                interactionSource = ctaSource,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .then(
                                        if (canResize) {
                                            Modifier
                                                .depthPressInput(ctaPress)
                                                .depthRaised(ctaSpec, ctaShape, DepthSize.SMALL, pressed = { ctaPress.value }, prewarmPress = true)
                                        } else {
                                            Modifier.depthInset(ctaSpec, ctaShape)
                                        }
                                    )
                                    .background(brush = ctaBrush, shape = ctaShape)
                                    .then(
                                        if (canResize) Modifier.depthPressOverlay(ctaSpec, ctaShape, DepthSize.SMALL) { ctaPress.value }
                                        else Modifier
                                    ),
                                shape = ctaShape,
                                enabled = canResize,
                                onClick = {
                                    val uri = selectedUri ?: return@Button

                                    // UX FIX: low-storage guard. Without this, a
                                    // nearly-full device just lets the export run
                                    // and fail late with a cryptic codec/IO error —
                                    // a novice user has no idea "penyimpanan penuh"
                                    // is the real cause. 250MB is a rough safety
                                    // margin, not an exact requirement.
                                    val freeMb = context.cacheDir.usableSpace / (1024 * 1024)
                                    if (freeMb < 250) {
                                        resultMessage = "Penyimpanan hampir penuh (tersisa ${freeMb}MB). Hapus beberapa file dulu sebelum memproses video."
                                        return@Button
                                    }

                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isProcessing = true
                                    resultMessage = null
                                    outputFile = null
                                    galleryUri = null
                                    resultThumbnailFile = null

                                    val id = UUID.randomUUID().toString()
                                    val thumbDir = ensureThumbDir(context.filesDir)
                                    val request = ResizeRequest(
                                        sourceUri = uri,
                                        outputFile = File(context.cacheDir, "resized_$id.mp4"),
                                        aspectRatio = aspectRatio,
                                        resolution = resolution,
                                        sourceWidth = sourceWidth,
                                        sourceHeight = sourceHeight,
                                        trimStartMs = startMs,
                                        trimEndMs = endMs,
                                        muteAudio = muteAudio,
                                        rotation = rotation,
                                        resizeMode = resizeMode,
                                        customWidth = customWidth,
                                        customHeight = customHeight,
                                        quality = quality,
                                        customBitrateKbps = customBitrateKbps,
                                        watermarkUri = watermarkUri,
                                        watermarkPosition = watermarkPosition,
                                        watermarkOpacityPercent = watermarkOpacityPercent.roundToInt(),
                                        watermarkScalePercent = watermarkScalePercent.roundToInt(),
                                        captionText = captionText,
                                        captionPosition = captionPosition,
                                        flip = flip,
                                        frameRate = frameRate
                                    )
                                    // Before/after comparison: this same thumbnail file is
                                    // already generated for Studio history once export
                                    // succeeds — resultThumbnailFile is set from startResize's
                                    // onDone callback below, not here, since the file on disk
                                    // doesn't exist yet at click time.
                                    val thumbnailFile = File(thumbDir, "thumb_$id.jpg")

                                    val needsLegacyPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
                                    val alreadyGranted = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED

                                    if (needsLegacyPermission && !alreadyGranted) {
                                        pendingRequest = request
                                        pendingThumbnailFile = thumbnailFile
                                        storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                    } else {
                                        startResize(request, thumbnailFile)
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ctaContentColor)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Resize video", color = ctaContentColor)
                            }
                            }
                        }
                    }
            }
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(resizerScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedUri == null) {
                VideoPickerCard(
                    onPickClick = { showVideoPicker = true }
                )
            } else if (durationMs > 0) {
                // Local val capture instead of !!: selectedUri is Compose mutable
                // state (custom getter), so Kotlin can't smart-cast it from the
                // `selectedUri == null` check above across into this branch.
                val currentUri = selectedUri
                if (currentUri != null) {
                    VideoEditorPreview(
                        uri = currentUri,
                        sourceWidth = sourceWidth,
                        sourceHeight = sourceHeight,
                        durationMs = durationMs,
                        filmstrip = filmstrip,
                        trimRange = trimRange,
                        isForeground = isForeground,
                        onTrimRangeChange = { trimRange = it },
                        onPickDifferent = {
                            if (hasCustomizedSettings) {
                                showChangeVideoConfirm = true
                            } else {
                                showVideoPicker = true
                            }
                        }
                    )
                }
            }

            if (selectedUri != null && durationMs > 0) {
                val startMs = (trimRange.start * durationMs).toLong()
                val endMs = (trimRange.endInclusive * durationMs).toLong()

                // Batch 82: kartu hasil/pesan dipindah ke ATAS pengaturan (dekat pratinjau) karena tombol Resize kini tetap
                // di dok bawah; layar menggulir ke atas otomatis saat hasil/pesan muncul (lihat resizerScrollState).
                resultMessage?.let { msg ->
                    DepthCard(shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(16.dp)) {
                            Text(msg, color = MaterialTheme.colorScheme.onSurface)

                            // "Preview sebelum-sesudah (before/after) berdampingan":
                            // a frame from the original source (reused from
                            // `filmstrip`, already extracted for the trim scrubber —
                            // no extra decode) next to a frame from the actual
                            // exported result (reused from the thumbnail already
                            // generated for Studio history). Each keeps its own real
                            // aspect ratio rather than being forced square, so a
                            // 16:9-to-9:16 resize is immediately, visually obvious —
                            // that visual contrast is the entire point of a
                            // before/after, not just two static images.
                            if (outputFile != null && resultThumbnailBitmap != null && filmstrip.isNotEmpty() && sourceWidth > 0 && sourceHeight > 0) {
                                Spacer(Modifier.height(14.dp))
                                Text("Sebelum vs sesudah", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Image(
                                            bitmap = filmstrip[filmstrip.size / 2].asImageBitmap(),
                                            contentDescription = "Sebelum",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(sourceWidth.toFloat() / sourceHeight.toFloat())
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text("Sebelum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        // Local val capture instead of !!: resultThumbnailBitmap
                                        // is Compose mutable state, so it can't smart-cast across
                                        // this nested composable scope even though the outer `if`
                                        // above already confirmed it's non-null.
                                        val resultBitmap = resultThumbnailBitmap
                                        if (resultBitmap != null) {
                                            Image(
                                                bitmap = resultBitmap.asImageBitmap(),
                                                contentDescription = "Sesudah",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(resultBitmap.width.toFloat() / resultBitmap.height.toFloat())
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text("Sesudah", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }

                            outputFile?.let { file ->
                                Spacer(Modifier.height(10.dp))
                                ExportResultActions(
                                    outputFile = file,
                                    onShare = { shareVideo(context, file) },
                                    onDeleted = {
                                        outputFile = null
                                        galleryUri = null
                                        resultThumbnailFile = null
                                        resultMessage = "Hasil dihapus."
                                    }
                                )
                            }
                        }
                    }
                }

                // Batch 148: bar tab dan isi tab bisa digeser kiri/kanan (ketuk tab tetap berlaku).
                SwipeableTabs(
                    selected = selectedSettingsTab,
                    onSelect = { selectedSettingsTab = it }
                ) { tab ->
                    when (tab) {
                        ResizerSettingsTab.PRESET -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preset media sosial", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                            }
                            Text(
                                "Sekali tap untuk atur resolusi & bitrate persis seperti rekomendasi platform-nya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            // contentPadding(end) ditambah supaya chip terakhir ("YouTube
                            // (16:9)") punya jarak dari tepi layar, bukan mepet-terpotong —
                            // baris ini tetap horizontal-scrollable, cuma sekarang kelihatan
                            // jelas ada ruang scroll, tidak terlihat seperti terpotong/cutoff.
                            DepthChipFlow(spacing = 10.dp) {
                                SocialPreset.ENTRIES.forEach { preset ->
                                    DepthChip(
                                        selected = selectedSocialPreset == preset,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                     selectedSocialPreset = preset
                                            aspectRatio = preset.aspectRatio
                                            resolution = ResolutionOption.CUSTOM
                                            customWidth = preset.width
                                            customHeight = preset.height
                                            quality = QualityOption.CUSTOM
                                            customBitrateKbps = preset.bitrateKbps
                                        },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                            selectedSocialPreset?.let { p ->
                                Text(
                                    "Dipakai: ${p.width}×${p.height}, ~${p.bitrateKbps} kbps. Mengubah resolusi/kualitas manual di bawah akan melepas preset ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        ResizerSettingsTab.UKURAN -> Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            OptionSection(
                                title = "Aspect ratio",
                                options = AspectRatioOption.ENTRIES,
                                labelOf = { it.label },
                                selected = aspectRatio,
                                onSelect = {
                                    aspectRatio = it
                                    selectedSocialPreset = null
                                    if (resolution == ResolutionOption.CUSTOM) resolution = ResolutionOption.ORIGINAL
                                }
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionRule("RESOLUSI")
                                DepthChipFlow(spacing = 10.dp) {
                                    ResolutionOption.ENTRIES.forEach { option ->
                                        val isSelected = option == resolution
                                        val label = if (option == ResolutionOption.CUSTOM && customWidth != null && customHeight != null) {
                                            "${customWidth}×${customHeight}"
                                        } else {
                                            option.label
                                        }
                                        DepthChip(
                                            selected = isSelected,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                     selectedSocialPreset = null
                                                if (option == ResolutionOption.CUSTOM) {
                                                    showCustomResDialog = true
                                                } else {
                                                    resolution = option
                                                }
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }

                            OptionSection(
                                title = "Mode resize",
                                options = ResizeMode.ENTRIES,
                                labelOf = { it.label },
                                selected = resizeMode,
                                onSelect = { resizeMode = it }
                            )
                            // UX FIX: "Crop" and "Stretch" alone don't tell a novice user
                            // what actually happens to their video — in particular that
                            // Stretch can visibly squash/distort it, which is easy to
                            // not notice until after the export finishes.
                            Text(
                                if (resizeMode == ResizeMode.CROP) {
                                    "Crop: sisi video yang tidak muat akan dipotong, tanpa distorsi."
                                } else {
                                    "Stretch: video ditekan/ditarik agar pas, gambar bisa terlihat gepeng."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ResizerSettingsTab.KUALITAS -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Kualitas / bitrate", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                            // UX: same reasoning as the Crop/Stretch caption above —
                            // "Rendah/Sedang/Tinggi" alone doesn't tell a novice user
                            // what they're trading off.
                            Text(
                                "Rendah = ukuran file lebih kecil, sedikit turun kualitas gambar. Tinggi = kualitas maksimal, ukuran file lebih besar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DepthChipFlow(spacing = 10.dp) {
                                QualityOption.ENTRIES.forEach { option ->
                                    val isSelected = option == quality
                                    val label = if (option == QualityOption.CUSTOM && customBitrateKbps != null) {
                                        "${customBitrateKbps} kbps"
                                    } else {
                                        option.label
                                    }
                                    DepthChip(
                                        selected = isSelected,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                     selectedSocialPreset = null
                                            if (option == QualityOption.CUSTOM) {
                                                showCustomBitrateDialog = true
                                            } else {
                                                quality = option
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                                // Not one of QualityOption.ENTRIES — this is a second
                                // entry point into the exact same quality=CUSTOM/
                                // customBitrateKbps state as the chips above, just
                                // driven by a target file size instead of a bitrate
                                // number. See TargetSizeDialog / requiredBitrateKbpsForTargetSize.
                                DepthChip(
                                    selected = false,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                     selectedSocialPreset = null
                                        showTargetSizeDialog = true
                                    },
                                    label = { Text("Ukuran target (MB)") }
                                )
                            }
                            // UX: gives a novice user a concrete before-you-commit
                            // number instead of an abstract "Rendah/Sedang/Tinggi"
                            // label — "will this actually fit in my WhatsApp/Story
                            // upload limit" is exactly the question file size
                            // controls exist to answer.
                            val estimatedBytes = remember(quality, customBitrateKbps, aspectRatio, resolution, resizeMode, customWidth, customHeight, muteAudio, startMs, endMs, sourceWidth, sourceHeight) {
                                VideoResizer.estimateOutputSizeBytes(
                                    ResizeRequest(
                                        sourceUri = Uri.EMPTY,
                                        outputFile = File(""),
                                        aspectRatio = aspectRatio,
                                        resolution = resolution,
                                        sourceWidth = sourceWidth,
                                        sourceHeight = sourceHeight,
                                        muteAudio = muteAudio,
                                        resizeMode = resizeMode,
                                        customWidth = customWidth,
                                        customHeight = customHeight,
                                        quality = quality,
                                        customBitrateKbps = customBitrateKbps
                                    ),
                                    durationMs = (endMs - startMs).coerceAtLeast(0L)
                                )
                            }
                            Text(
                                if (quality == QualityOption.ORIGINAL) {
                                    "Original: ukuran mengikuti hasil encoder bawaan, tidak bisa diprediksi di sini."
                                } else if (estimatedBytes != null) {
                                    "Perkiraan ukuran: ~${formatFileSize(estimatedBytes)} (kasar, hasil asli bisa sedikit berbeda)."
                                } else {
                                    "Pilih video untuk melihat perkiraan ukuran."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ResizerSettingsTab.OVERLAY -> Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.BrandingWatermark,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Watermark / logo", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                                    }
                                    if (watermarkUri == null) {
                                        ReliefTextButton(onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pickWatermarkLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }) { Text("Pilih gambar") }
                                    } else {
                                        ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); watermarkUri = null }) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Hapus")
                                        }
                                    }
                                }
                                // Local val capture instead of !!: watermarkUri is Compose mutable
                                // state, so it can't smart-cast from the null check below.
                                val currentWatermarkUri = watermarkUri
                                if (currentWatermarkUri != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        AsyncThumbnail(uri = currentWatermarkUri)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Posisi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            DepthChipFlow(spacing = 8.dp) {
                                                WatermarkPosition.ENTRIES.forEach { pos ->
                                                    DepthChip(
                                                        selected = pos == watermarkPosition,
                                                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); watermarkPosition = pos },
                                                        label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text("Ukuran: ${watermarkScalePercent.roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    DepthSlider(
                                        value = watermarkScalePercent,
                                        onValueChange = { watermarkScalePercent = it },
                                        valueRange = 5f..50f
                                    )
                                    Text("Transparansi: ${watermarkOpacityPercent.roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    DepthSlider(
                                        value = watermarkOpacityPercent,
                                        onValueChange = { watermarkOpacityPercent = it },
                                        valueRange = 10f..100f
                                    )
                                } else {
                                    Text(
                                        "Opsional: tempel logo/watermark PNG di salah satu sudut video hasil resize.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Caption overlay — short burned-in text (white + black
                            // outline, fixed style/size), positioned with the same
                            // WatermarkPosition picker the watermark section above uses.
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.ClosedCaption,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Caption", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                                }
                                OutlinedTextField(
                                    value = captionText,
                                    onValueChange = { captionText = it },
                                    placeholder = { Text("Tulis caption singkat…") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (captionText.isNotBlank()) {
                                    DepthChipFlow(spacing = 8.dp) {
                                        WatermarkPosition.ENTRIES.forEach { pos ->
                                            DepthChip(
                                                selected = pos == captionPosition,
                                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); captionPosition = pos },
                                                label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        "Opsional: teks singkat yang ikut ter-render permanen di video hasil resize.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        ResizerSettingsTab.LAINNYA -> Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            OptionSection(
                                title = "Rotasi",
                                options = RotationOption.ENTRIES,
                                labelOf = { it.label },
                                selected = rotation,
                                onSelect = { rotation = it }
                            )

                            OptionSection(
                                title = "Flip / cermin",
                                options = FlipOption.ENTRIES,
                                labelOf = { it.label },
                                selected = flip,
                                onSelect = { flip = it }
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OptionSection(
                                    title = "Frame rate",
                                    options = FrameRateOption.ENTRIES,
                                    labelOf = { it.label },
                                    selected = frameRate,
                                    onSelect = { frameRate = it }
                                )
                                if (frameRate != FrameRateOption.ORIGINAL) {
                                    Text(
                                        "Frame yang melebihi ${frameRate.fps} fps akan dibuang agar video terasa lebih halus/hemat ukuran; frame rate sumber yang lebih rendah tidak akan dipaksa naik.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Bisukan audio", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                                DepthSwitch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                            }
                        }
                    }
                }

            }
        }
    }
    if (showVideoPicker) {
        VideoPickerScreen(
            onVideoSelected = { uri ->
                showVideoPicker = false
                handlePickedVideo(uri)
            },
            onCancel = { showVideoPicker = false }
        )
    }
    }
}

/**
 * A picked video's queue state within [BatchScreen]. Kept separate from
 * [ResizeRequest] because a batch item's width/height/duration aren't known
 * until it's actually about to be processed (read lazily, one at a time,
 * rather than probing every picked file up front with MediaMetadataRetriever
 * before the user even taps Start — that cost scales with how many videos
 * they picked and buys nothing if they cancel before starting).
 */
private data class BatchItem(
    val uri: Uri,
    val displayName: String,
    val status: BatchStatus = BatchStatus.Waiting
)

private sealed class BatchStatus {
    data object Waiting : BatchStatus()
    data class Processing(val percent: Int) : BatchStatus()
    data object Done : BatchStatus()
    data class Failed(val message: String) : BatchStatus()
    data object Cancelled : BatchStatus()
}

/** Best-effort content display name for a picked Uri, for the queue list. Falls back to the Uri's last path segment if the provider doesn't expose OpenableColumns. */
private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "video"
}

/**
 * Batch export: same resize/quality/watermark settings applied to several
 * videos in one queued run, one at a time (Media3's Transformer is not
 * designed to run more than one export concurrently on a single device —
 * queuing sequentially is both simpler and the actually-supported way to
 * do this, matching how CapCut/InShot-style "batch export" works too).
 *
 * Deliberately **not** included here: per-video trimming. Each picked video
 * has its own length, so a single shared trim range wouldn't mean the same
 * thing across all of them — this exports each video in full. Everything
 * else (aspect ratio, resolution/custom, resize mode, rotation, mute,
 * quality/bitrate, watermark, and the one-tap social presets) is shared
 * across the whole batch, same as picking those once for all selected
 * clips.
 */
@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun BatchScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var items by remember { mutableStateOf<List<BatchItem>>(emptyList()) }
    // Per-item preview thumbnail, keyed by Uri rather than added as a field
    // on BatchItem itself — BatchItem is a plain data class copied a lot
    // (status updates during processing), and a Bitmap field would mean
    // re-copying/re-comparing a Bitmap on every single one of those status
    // updates for no reason. A side map keyed by Uri stays populated across
    // those copies with zero extra cost.
    var thumbnails by remember { mutableStateOf<Map<Uri, Bitmap>>(emptyMap()) }
    var isProcessing by remember { mutableStateOf(false) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var activeTransformer by remember { mutableStateOf<androidx.media3.transformer.Transformer?>(null) }
    // BUG FIX: see cancelBatch() below — Transformer.cancel() never invokes
    // the onDone callback the loop below is suspended waiting on, so
    // without capturing (and actually cancelling) the loop's own
    // coroutine Job, "Batalkan batch" only ever reset UI state while the
    // real background loop kept silently hanging forever, able to race
    // with a fresh loop if the user pressed "Proses semua" again.
    var batchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var summaryMessage by remember { mutableStateOf<String?>(null) }

    var aspectRatio by remember { mutableStateOf(AspectRatioOption.ORIGINAL) }
    var resolution by remember { mutableStateOf(ResolutionOption.ORIGINAL) }
    var resizeMode by remember { mutableStateOf(ResizeMode.CROP) }
    var rotation by remember { mutableStateOf(RotationOption.NONE) }
    // Batch 12: same controls ResizerScreen already has, extended here so
    // batch jobs aren't limited to a narrower option set than a single
    // export — see CHANGELOG's Batch 9 "Not done this batch" for why this
    // was deferred originally.
    var flip by remember { mutableStateOf(FlipOption.NONE) }
    var frameRate by remember { mutableStateOf(FrameRateOption.ORIGINAL) }
    var muteAudio by remember { mutableStateOf(false) }
    var showCustomResDialog by remember { mutableStateOf(false) }
    var customWidth by remember { mutableStateOf<Int?>(null) }
    var customHeight by remember { mutableStateOf<Int?>(null) }
    var quality by remember { mutableStateOf(QualityOption.ORIGINAL) }
    var showCustomBitrateDialog by remember { mutableStateOf(false) }
    var customBitrateKbps by remember { mutableStateOf<Int?>(null) }
    // "Ukuran target (MB)" for batch: unlike ResizerScreen's TargetSizeDialog
    // (one video, one known duration, so MB->kbps can be shown live),
    // batch items can each have a different duration — so this just stores
    // the target size itself, and startBatch() below solves MB->kbps
    // separately for *each* item against that item's own probed duration
    // right before building its ResizeRequest.
    var targetSizeMb by remember { mutableStateOf<Double?>(null) }
    var showTargetSizeDialog by remember { mutableStateOf(false) }
    var watermarkUri by remember { mutableStateOf<Uri?>(null) }
    var watermarkPosition by remember { mutableStateOf(WatermarkPosition.BOTTOM_RIGHT) }
    var watermarkOpacityPercent by remember { mutableFloatStateOf(70f) }
    var watermarkScalePercent by remember { mutableFloatStateOf(18f) }
    var captionText by remember { mutableStateOf("") }
    var captionPosition by remember { mutableStateOf(WatermarkPosition.BOTTOM_RIGHT) }
    var selectedSocialPreset by remember { mutableStateOf<SocialPreset?>(null) }

    // Batch 92: komposisi BERTAHAP. Layar ini memuat ~45 DepthChip (8 LazyRow) + OutlinedTextField; semuanya dikomposisi + digambar
    // (bayangan blur langsung, bake latar belum siap) di SATU frame ketukan -> transisi tab Ekspor Batch tersendat. Kini frame
    // pertama hanya kerangka ringan (bar atas, teks, tombol pilih, antrean); sisanya masuk satu kelompok per frame (di luar
    // layar-lipat, jadi tak terlihat sebagai "kosong" — beda dgn penundaan Batch 90 yang menunggu transisi selesai).
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (nextStage in 1..BATCH_LAST_STAGE) {
            withFrameNanos { }
            stage = nextStage
        }
    }

    // Shared with ResizerScreen via the same SharedPreferences key, so the
    // permission is asked at most once across the whole app — not once per
    // screen. See the fix note on ResizerScreen's identical block.
    val appPrefs = remember { context.getSharedPreferences("video_resizer_prefs", android.content.Context.MODE_PRIVATE) }
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* no-op either way */ }

    val pickVideosLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            // Batch 74 (guard threading): takePersistableUriPermission + query nama = IPC/I/O (hingga 20 URI berurutan);
            // dulu jalan langsung di Main di callback launcher. Kini di Dispatchers.IO; state diisi kembali di Main.
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    uris.map { uri ->
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        BatchItem(uri = uri, displayName = queryDisplayName(context, uri))
                    }
                }
                items = picked
                thumbnails = emptyMap()
                summaryMessage = null
            }
        }
    }

    // Per-item preview thumbnail for the queue list below. count=1 makes
    // FilmstripExtractor grab a single frame at time 0 regardless of the
    // durationMs argument (see its fraction-for-count==1 branch), so a
    // real duration isn't needed here — the dummy 1L is never actually
    // used by that code path. Skips any Uri already in the map so picking
    // more videos on top of an existing queue doesn't re-decode ones
    // already thumbnailed.
    LaunchedEffect(items) {
        val missing = items.map { it.uri }.filter { it !in thumbnails }
        if (missing.isEmpty()) return@LaunchedEffect
        for (uri in missing) {
            FilmstripExtractor.stream(context, uri, durationMs = 1L, count = 1, targetHeightPx = 96)
                .collect { frames -> thumbnails = thumbnails + (uri to frames.first()) }
        }
    }

    val pickWatermarkLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            watermarkUri = uri
        }
    }

    // Same single-queue-slot pattern as the single-video screen's
    // startResize/cancelResize: only one Transformer is ever active at a
    // time, so there's only ever one thing to cancel.
    fun cancelBatch() {
        activeTransformer?.cancel()
        activeTransformer = null
        // BUG FIX (root cause): Transformer.cancel() above stops the
        // encoder, but it does NOT invoke the onDone callback the loop
        // coroutine is suspended on via `done.await()` — so without this,
        // that coroutine would hang forever, invisible, still holding a
        // reference into this screen's state and able to race with a
        // fresh startBatch() call if the user pressed "Proses semua"
        // again right after cancelling. Cancelling the Job directly is
        // what actually unblocks/terminates that suspended await.
        batchJob?.cancel()
        batchJob = null
        isProcessing = false
        items = items.mapIndexed { idx, item ->
            if (idx == currentIndex || item.status is BatchStatus.Waiting) item.copy(status = BatchStatus.Cancelled) else item
        }
        currentIndex = -1
        ExportForegroundService.stop(context)
        summaryMessage = "Batch dibatalkan."
    }

    fun startBatch() {
        if (items.isEmpty() || isProcessing) return
        val freeMb = context.cacheDir.usableSpace / (1024 * 1024)
        if (freeMb < 250) {
            summaryMessage = "Penyimpanan hampir penuh (tersisa ${freeMb}MB). Hapus beberapa file dulu sebelum memproses batch."
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        isProcessing = true
        summaryMessage = null
        items = items.map { it.copy(status = BatchStatus.Waiting) }
        ExportForegroundService.start(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            !appPrefs.getBoolean("notif_permission_asked", false)
        ) {
            appPrefs.edit().putBoolean("notif_permission_asked", true).apply()
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        batchJob = scope.launch {
            var successCount = 0
            var failCount = 0
            for (i in items.indices) {
                currentIndex = i
                items = items.toMutableList().also { it[i] = it[i].copy(status = BatchStatus.Processing(0)) }
                val item = items[i]

                val (w, h, dur) = withContext(Dispatchers.IO) {
                    val retriever = MediaMetadataRetriever()
                    runCatching {
                        retriever.setDataSource(context, item.uri)
                        val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        val vw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                        val vh = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                        Triple(vw, vh, d)
                    }.getOrElse { Triple(0, 0, 0L) }.also { retriever.release() }
                }

                if (dur <= 0) {
                    items = items.toMutableList().also {
                        it[i] = it[i].copy(status = BatchStatus.Failed("Tidak bisa membaca video ini"))
                    }
                    failCount++
                    continue
                }

                val id = UUID.randomUUID().toString()
                val thumbDir = ensureThumbDir(context.filesDir)
                // Target-size mode resolves per item here, against this
                // item's own probed `dur` — see targetSizeMb's doc comment
                // above for why this can't be solved once for the whole
                // queue. Falls back to MIN_BITRATE_KBPS (best effort) in the
                // rare case the requested size is impossible for this one
                // item's duration, rather than failing that item outright.
                val tsMb = targetSizeMb
                val effectiveQuality = if (tsMb != null) QualityOption.CUSTOM else quality
                val effectiveCustomBitrateKbps = if (tsMb != null) {
                    VideoResizer.requiredBitrateKbpsForTargetSize(tsMb, dur, muteAudio) ?: VideoResizer.MIN_BITRATE_KBPS
                } else {
                    customBitrateKbps
                }
                val request = ResizeRequest(
                    sourceUri = item.uri,
                    outputFile = File(context.cacheDir, "resized_$id.mp4"),
                    aspectRatio = aspectRatio,
                    resolution = resolution,
                    sourceWidth = w,
                    sourceHeight = h,
                    trimStartMs = 0L,
                    trimEndMs = dur,
                    muteAudio = muteAudio,
                    rotation = rotation,
                    flip = flip,
                    frameRate = frameRate,
                    resizeMode = resizeMode,
                    customWidth = customWidth,
                    customHeight = customHeight,
                    quality = effectiveQuality,
                    customBitrateKbps = effectiveCustomBitrateKbps,
                    watermarkUri = watermarkUri,
                    watermarkPosition = watermarkPosition,
                    watermarkOpacityPercent = watermarkOpacityPercent.roundToInt(),
                    watermarkScalePercent = watermarkScalePercent.roundToInt(),
                    captionText = captionText,
                    captionPosition = captionPosition
                )
                val thumbnailFile = File(thumbDir, "thumb_$id.jpg")

                val done = kotlinx.coroutines.CompletableDeferred<Boolean>()
                activeTransformer = runResize(
                    context, scope, request, thumbnailFile,
                    onProgress = { percent ->
                        items = items.toMutableList().also { it[i] = it[i].copy(status = BatchStatus.Processing(percent)) }
                        ExportForegroundService.updateProgress(context, percent)
                    }
                ) { message, resultFile, _ ->
                    items = items.toMutableList().also {
                        it[i] = it[i].copy(
                            status = if (resultFile != null) BatchStatus.Done else BatchStatus.Failed(message)
                        )
                    }
                    done.complete(resultFile != null)
                }
                val ok = done.await()
                if (ok) successCount++ else failCount++
                activeTransformer = null
            }
            ExportForegroundService.stop(context)
            isProcessing = false
            currentIndex = -1
            batchJob = null
            summaryMessage = "Selesai: $successCount berhasil" + if (failCount > 0) ", $failCount gagal." else "."
        }
    }

    if (showCustomResDialog) {
        CustomResolutionDialog(
            initialWidth = customWidth ?: 1080,
            initialHeight = customHeight ?: 1920,
            onDismiss = { showCustomResDialog = false },
            onSave = { w, h ->
                customWidth = w
                customHeight = h
                resolution = ResolutionOption.CUSTOM
                showCustomResDialog = false
            }
        )
    }
    if (showCustomBitrateDialog) {
        CustomBitrateDialog(
            initialKbps = customBitrateKbps,
            onDismiss = { showCustomBitrateDialog = false },
            onSave = { kbps ->
                customBitrateKbps = kbps
                quality = QualityOption.CUSTOM
                showCustomBitrateDialog = false
            }
        )
    }

    if (showTargetSizeDialog) {
        BatchTargetSizeDialog(
            initialMb = targetSizeMb,
            onDismiss = { showTargetSizeDialog = false },
            onSave = { mb ->
                targetSizeMb = mb
                showTargetSizeDialog = false
            }
        )
    }

    // UX FIX (Batch 43, audit "back/cancel belum merata"): both the
    // system back gesture and the toolbar arrow used to silently call
    // cancelBatch() + onBack() with zero warning while a batch export
    // was actively running — the same gap ResizerScreen/CompressorScreen
    // already closed for themselves via showExitWhileProcessingConfirm.
    // Only asks when isProcessing; back while idle behaves exactly as
    // before (immediate onBack(), no dialog).
    var showExitWhileProcessingConfirm by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = true) {
        if (isProcessing) showExitWhileProcessingConfirm = true else onBack()
    }
    if (showExitWhileProcessingConfirm) {
        AlertDialog(
            onDismissRequest = { showExitWhileProcessingConfirm = false },
            title = { Text("Batalkan proses?") },
            text = { Text("Batch sedang diproses. Keluar sekarang akan menghentikan dan membatalkan seluruh antrean ini.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showExitWhileProcessingConfirm = false
                    cancelBatch()
                    onBack()
                }) { Text("Batalkan proses", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showExitWhileProcessingConfirm = false }) { Text("Tetap di sini") }
            }
        )
    }

    // Batch 102: state gulir diangkat supaya header ikut menggulir; padding 16dp dipindah ke DALAM area gulir (dulu di luar ->
    // pita 16dp di sekeliling layar tak merespons seretan).
    val batchScrollState = rememberScrollState()
    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        topBar = {
            ToolTopBar(
                title = "Ekspor Batch",
                onBack = { if (isProcessing) showExitWhileProcessingConfirm = true else onBack() },
                scrollState = batchScrollState
            )
        },
        // Batch 152: aksi utama di DOK TETAP (pola sama dgn Resizer/Kompres).
        bottomBar = {
            if (items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollable(batchScrollState, Orientation.Vertical, reverseDirection = true)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .depthRaised(LocalDepthSpec.current, RoundedCornerShape(26.dp), DepthSize.MEDIUM)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (isProcessing) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Memproses video ${(currentIndex + 1).coerceAtLeast(1)} dari ${items.size}…",
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            ReliefOutlinedButton(
                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); cancelBatch() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Batalkan batch")
                            }
                        }
                    } else {
                        ReliefButton(
                            onClick = { startBatch() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Proses semua (${items.size})")
                        }
                    }
                }
            }
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(batchScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Terapkan pengaturan yang sama ke beberapa video sekaligus, diproses satu per satu. Trim per-video tidak tersedia di sini — setiap video diproses utuh.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ReliefOutlinedButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pickVideosLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                enabled = !isProcessing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (items.isEmpty()) "Pilih beberapa video" else "Ganti pilihan video (${items.size} dipilih)")
            }

            if (items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                val thumb = thumbnails[item.uri]
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            Icons.Filled.Movie,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    item.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val statusText = when (val s = item.status) {
                                is BatchStatus.Waiting -> if (isProcessing) "Menunggu" else ""
                                is BatchStatus.Processing -> "${s.percent}%"
                                is BatchStatus.Done -> "Selesai"
                                is BatchStatus.Failed -> "Gagal"
                                is BatchStatus.Cancelled -> "Dibatalkan"
                            }
                            val statusColor = when (item.status) {
                                is BatchStatus.Done -> MaterialTheme.colorScheme.primary
                                is BatchStatus.Failed -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            if (statusText.isNotEmpty()) {
                                Text(statusText, style = MaterialTheme.typography.bodySmall, color = statusColor)
                            }
                        }
                        if (idx == currentIndex && item.status is BatchStatus.Processing) {
                            DepthProgressBar(
                                progress = { item.status.percent / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                height = 10.dp
                            )
                        }
                    }
                }
            }

            if (stage >= 1) {
                // BUG FIX (illogical leftover): selectedSocialPreset was already
                // being declared and defensively reset to null in several
                // places here, as if a preset could be active — but there was
                // never actually a picker UI in this screen to set it to
                // anything in the first place, so it was permanently dead
                // state. Completing it properly here instead of deleting it,
                // since batch export sharing the same one-tap presets as
                // single-video export is the more useful outcome — same
                // behavior as the main screen's version.
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Public,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preset media sosial", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    }
                    Text(
                        "Sekali tap untuk atur resolusi & bitrate persis seperti rekomendasi platform-nya — berlaku untuk semua video di antrian ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DepthChipFlow(spacing = 10.dp, cached = true) {
                        SocialPreset.ENTRIES.forEach { preset ->
                            DepthChip(
                                selected = selectedSocialPreset == preset,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                 selectedSocialPreset = preset
                                    aspectRatio = preset.aspectRatio
                                    resolution = ResolutionOption.CUSTOM
                                    customWidth = preset.width
                                    customHeight = preset.height
                                    quality = QualityOption.CUSTOM
                                    customBitrateKbps = preset.bitrateKbps
                                    targetSizeMb = null
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    selectedSocialPreset?.let { p ->
                        Text(
                            "Dipakai: ${p.width}×${p.height}, ~${p.bitrateKbps} kbps. Mengubah resolusi/kualitas manual di bawah akan melepas preset ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OptionSection(
                    title = "Aspect ratio",
                    options = AspectRatioOption.ENTRIES,
                    labelOf = { it.label },
                    selected = aspectRatio,
                    cachedChips = true,
                    onSelect = {
                        aspectRatio = it
                        selectedSocialPreset = null
                        if (resolution == ResolutionOption.CUSTOM) resolution = ResolutionOption.ORIGINAL
                    }
                )
            }

            if (stage >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionRule("RESOLUSI")
                    DepthChipFlow(spacing = 10.dp, cached = true) {
                        ResolutionOption.ENTRIES.forEach { option ->
                            val isSelected = option == resolution
                            val label = if (option == ResolutionOption.CUSTOM && customWidth != null && customHeight != null) {
                                "${customWidth}×${customHeight}"
                            } else option.label
                            DepthChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                 selectedSocialPreset = null
                                    if (option == ResolutionOption.CUSTOM) showCustomResDialog = true else resolution = option
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                OptionSection(
                    title = "Mode resize",
                    options = ResizeMode.ENTRIES,
                    labelOf = { it.label },
                    selected = resizeMode,
                    cachedChips = true,
                    onSelect = { resizeMode = it }
                )
                Text(
                    if (resizeMode == ResizeMode.CROP) {
                        "Crop: sisi video yang tidak muat akan dipotong, tanpa distorsi."
                    } else {
                        "Stretch: video ditekan/ditarik agar pas, gambar bisa terlihat gepeng."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (stage >= 3) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Kualitas / bitrate", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        "Rendah = ukuran file lebih kecil, sedikit turun kualitas gambar. Tinggi = kualitas maksimal, ukuran file lebih besar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DepthChipFlow(spacing = 10.dp, cached = true) {
                        QualityOption.ENTRIES.forEach { option ->
                            val isSelected = option == quality && targetSizeMb == null
                            val label = if (option == QualityOption.CUSTOM && customBitrateKbps != null) {
                                "${customBitrateKbps} kbps"
                            } else option.label
                            DepthChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                 selectedSocialPreset = null
                                    targetSizeMb = null
                                    if (option == QualityOption.CUSTOM) showCustomBitrateDialog = true else quality = option
                                },
                                label = { Text(label) }
                            )
                        }
                        // Not one of QualityOption.ENTRIES, same "second entry
                        // point into CUSTOM" idea as ResizerScreen's identical
                        // chip — see targetSizeMb's doc comment above for how
                        // batch resolves this per item instead of once.
                        DepthChip(
                            selected = targetSizeMb != null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);                                 selectedSocialPreset = null
                                showTargetSizeDialog = true
                            },
                            label = { Text(targetSizeMb?.let { "${it} MB" } ?: "Ukuran target (MB)") }
                        )
                    }
                    if (targetSizeMb != null) {
                        Text(
                            "Bitrate akan dihitung per video sesuai durasi masing-masing saat batch diproses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OptionSection(
                    title = "Rotasi",
                    options = RotationOption.ENTRIES,
                    labelOf = { it.label },
                    selected = rotation,
                    cachedChips = true,
                    onSelect = { rotation = it }
                )
            }

            if (stage >= 4) {
                OptionSection(
                    title = "Flip / cermin",
                    options = FlipOption.ENTRIES,
                    labelOf = { it.label },
                    selected = flip,
                    cachedChips = true,
                    onSelect = { flip = it }
                )

                OptionSection(
                    title = "Frame rate",
                    options = FrameRateOption.ENTRIES,
                    labelOf = { it.label },
                    selected = frameRate,
                    cachedChips = true,
                    onSelect = { frameRate = it }
                )

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Mute audio", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
                    DepthSwitch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                }
            }

            if (stage >= 5) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Watermark / logo", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                        if (watermarkUri == null) {
                            ReliefTextButton(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pickWatermarkLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text("Pilih gambar") }
                        } else {
                            ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); watermarkUri = null }) { Text("Hapus") }
                        }
                    }
                    if (watermarkUri != null) {
                        DepthChipFlow(spacing = 8.dp, cached = true) {
                            WatermarkPosition.ENTRIES.forEach { pos ->
                                DepthChip(
                                    selected = pos == watermarkPosition,
                                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); watermarkPosition = pos },
                                    label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionRule("CAPTION")
                    OutlinedTextField(
                        value = captionText,
                        onValueChange = { captionText = it },
                        placeholder = { Text("Tulis caption singkat…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (captionText.isNotBlank()) {
                        DepthChipFlow(spacing = 8.dp, cached = true) {
                            WatermarkPosition.ENTRIES.forEach { pos ->
                                DepthChip(
                                    selected = pos == captionPosition,
                                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); captionPosition = pos },
                                    label = { Text(pos.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            if (stage >= 6) {
                summaryMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Medium)
                }

                Text(
                    "Hasil setiap video otomatis tersimpan ke Galeri > Movies > VideoResizer dan muncul di Riwayat, sama seperti export satu-per-satu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


/** Batch 146: porsi tinggi layar maksimal untuk kotak pratinjau editor. */
private const val PREVIEW_HEIGHT_FRACTION = 0.26f

/**
 * Unified video editor preview: the ExoPlayer preview, the filmstrip, the
 * trim range handles, and a live playhead all live in one component so the
 * "video's own timeline" and the "trim scrubber" are the same thing, not two
 * separate controls.
 */
@Composable
private fun VideoEditorPreview(
    uri: Uri,
    sourceWidth: Int,
    sourceHeight: Int,
    durationMs: Long,
    filmstrip: List<Bitmap>,
    trimRange: ClosedFloatingPointRange<Float>,
    isForeground: Boolean,
    onTrimRangeChange: (ClosedFloatingPointRange<Float>) -> Unit,
    onPickDifferent: () -> Unit,
    belowPreview: (@Composable () -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(PREVIEW_AUDIO, true)
            setMediaItem(MediaItem.fromUri(uri))
            // Batch 99: geser/ketuk linimasa memindahkan pratinjau secara langsung -> lompat ke keyframe terdekat (cepat, mulus).
            setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
            prepare()
        }
    }

    var isPlaying by remember(uri) { mutableStateOf(false) }
    // Batch 99: mode LAYAR PENUH sungguhan (dialog layar penuh, landscape otomatis utk video lebar). Versi lama hanya mengganti tinggi
    // kotak 220dp <-> lebar/rasio (= 191dp utk 16:9), jadi "memperbesar" malah MENGECILKAN. Kembali ke keadaan biasa tiap video baru.
    var isFullscreen by remember(uri) { mutableStateOf(false) }
    var inlinePlayerView by remember { mutableStateOf<PlayerView?>(null) }

    // BUG FIX: since ResizerScreen (and this preview inside it) now stays
    // permanently composed even while Studio/Batch is open on top of it
    // (see VideoResizerApp's overlay fix), this player is no longer
    // destroyed just by navigating away — so without this, a video that
    // was playing would keep playing its audio in the background behind
    // the Studio/Batch screen. This pauses it the moment ResizerScreen
    // stops being the visible screen, and leaves it paused (not resumed)
    // when coming back — matching normal "you left, it stopped" behavior.
    LaunchedEffect(isForeground) {
        if (!isForeground) {
            exoPlayer.pause()
            isPlaying = false
        }
    }

    // FIX: Ghost Audio Background.
    // Releasing only onDispose isn't enough: launching the system Photo
    // Picker (via "Ganti video") backgrounds this Activity with
    // onPause()/onStop() but does NOT recompose this node away, so the
    // player never learns it should stop. This lifecycle observer forces
    // an explicit pause the moment the Activity loses foreground.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(exoPlayer, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
                isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        // Fokus audio direbut/ditolak -> ExoPlayer jeda sendiri; tombol harus ikut.
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady) isPlaying = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val startMs = (trimRange.start * durationMs).toLong()
    val endMs = (trimRange.endInclusive * durationMs).toLong()
    var controlsVisible by remember { mutableStateOf(true) }

    // PERF: updated every 100ms while playing — unboxed Float avoids an
    // allocation on every one of those ticks.
    var playheadFraction by remember(uri) { mutableFloatStateOf(0f) }

    // Batch 127 (user: pratinjau trim "tidak pernah benar-benar diputar dari awal bagian trim"): true = Play berikutnya WAJIB mulai
    // dari awal potongan. Menyala saat video baru, saat handle digeser (pratinjau ditaruh di handle itu; di handle akhir tinggal
    // 150 ms -> dulu Play hanya memutar 150 ms lalu berhenti), dan saat putaran selesai. Padam saat user memindahkan posisi di
    // linimasa atau mulai memutar, jadi jeda lalu lanjut tetap melanjutkan di posisi yang sama (permintaan Batch 99).
    var playFromTrimStart by remember(uri) { mutableStateOf(true) }

    // Batch 99: pindahkan posisi pratinjau (dan kepala-putar) ke [ms]; dipakai geser handle, ketuk/geser linimasa, slider layar penuh.
    // Batch 127: [exact] = seek akurat-frame (EXACT). Bawaan CLOSEST_SYNC hanya mendarat di keyframe terdekat, bisa detik-an sebelum/
    // sesudah [ms], sehingga Play "dari awal potongan" sebenarnya mulai di tempat lain. EXACT hanya untuk titik yang HARUS tepat
    // (mulai putar, handle dilepas); selama menggeser tetap CLOSEST_SYNC karena seek EXACT beruntun tak sempat selesai (gambar macet).
    fun seekPreview(ms: Long, exact: Boolean = false) {
        val target = ms.coerceIn(0L, durationMs.coerceAtLeast(0L))
        exoPlayer.setSeekParameters(
            if (exact) androidx.media3.exoplayer.SeekParameters.EXACT else androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC
        )
        exoPlayer.seekTo(target)
        playheadFraction = if (durationMs > 0) (target.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    }

    // Batch 127: pratinjau yang baru dibuka dengan trim tersimpan (mis. "Edit ulang") langsung menampilkan awal potongan, bukan detik 0.
    LaunchedEffect(exoPlayer) {
        if (startMs > 0L) seekPreview(startMs, exact = true)
    }

    // Satu-satunya jalur play/pause (tombol kotak & layar penuh). Mulai dari awal potongan (seek EXACT) bila [playFromTrimStart] atau
    // posisi di luar rentang trim; jeda lalu lanjut di dalam rentang mempertahankan posisi persis.
    fun togglePlay() {
        if (isPlaying) {
            exoPlayer.pause()
        } else {
            val pos = exoPlayer.currentPosition
            // Batch 128 (user: "setiap playback selalu delay sepersekian detik"): seek EXACT = bilas codec + decode ulang dari keyframe
            // (puluhan-ratusan md) sebelum frame pertama keluar. Lewati bila pratinjau SUDAH diparkir tepat di awal potongan (handle awal
            // dilepas, putaran selesai, video baru): itu kasus tersering, dan di situ seek hanya menunda Play tanpa mengubah apa pun.
            val parkedAtStart = kotlin.math.abs(pos - startMs) <= 40L
            val outOfRange = pos < startMs - 40L || pos >= endMs
            if (outOfRange || (playFromTrimStart && !parkedAtStart)) seekPreview(startMs, exact = true)
            playFromTrimStart = false
            exoPlayer.play()
        }
        // Baca dari pemutar (bukan membalik nilai lama): listener sudah bisa mengubahnya, dan fokus audio bisa ditolak.
        isPlaying = exoPlayer.playWhenReady
        controlsVisible = true
    }

    // Poll posisi saat memutar; berhenti OTOMATIS di batas akhir potongan (dulu terus memutar melewati trim sampai video habis).
    // Batch 127: tidur hanya sampai batas akhir (maks 100 ms) agar berhenti tepat di akhir potongan, bukan terlambat hingga 100 ms.
    LaunchedEffect(exoPlayer, isPlaying, startMs, endMs) {
        while (isPlaying) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0)
            playheadFraction = if (durationMs > 0) (pos.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            if (pos >= endMs || exoPlayer.playbackState == androidx.media3.common.Player.STATE_ENDED) {
                exoPlayer.pause()
                isPlaying = false
                playFromTrimStart = true
                // Batch 128: kembali ke awal potongan SEKARANG (selagi jeda), sehingga Play berikutnya tak perlu seek lagi (instan).
                seekPreview(startMs, exact = true)
                controlsVisible = true
            } else {
                kotlinx.coroutines.delay((endMs - pos).coerceIn(8L, 100L))
            }
        }
    }

    // BUG FIX (reported: play/pause button never fades, whether playing or
    // paused/static): there used to be no auto-hide logic at all — the
    // button sat permanently opaque on top of the video, which is both
    // visually noisy over a static (paused) frame and, more importantly,
    // stays in the way *during* playback when a standard player's controls
    // are expected to step aside. `controlsVisible` drives a fade; it's
    // reset to true (and the hide timer restarted) on every play/pause tap
    // and on every direct tap on the video itself, but only actually
    // *counts down* to hidden while playing — while paused/static the
    // button stays visible, since there's nothing to watch unobstructed.
    LaunchedEffect(isPlaying, controlsVisible) {
        if (isPlaying && controlsVisible) {
            kotlinx.coroutines.delay(2500)
            controlsVisible = false
        }
    }

    if (isFullscreen) {
        VideoFullscreenDialog(
            exoPlayer = exoPlayer,
            inlineView = inlinePlayerView,
            landscape = sourceWidth > 0 && sourceHeight > 0 && sourceWidth.toFloat() / sourceHeight.toFloat() > 1.05f,
            isPlaying = isPlaying,
            startMs = startMs,
            endMs = endMs,
            onTogglePlay = { togglePlay() },
            onSeek = { seekPreview(it) },
            onDismiss = { isFullscreen = false }
        )
    }

    DepthCard(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Batch 146: tinggi maksimal mengikuti tinggi layar (26%, 160..300dp) supaya deret tab terlihat tanpa menggulir; lebar kotak
            // mengikuti rasio video ASLI (tanpa pita hitam).
            val screenHeightDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
            val maxPlayerHeight = (screenHeightDp * PREVIEW_HEIGHT_FRACTION).dp.coerceIn(160.dp, 300.dp)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val videoAspectRatio = remember(sourceWidth, sourceHeight) {
                    if (sourceWidth > 0 && sourceHeight > 0) sourceWidth.toFloat() / sourceHeight.toFloat() else 16f / 9f
                }
                val playerHeight = (maxWidth / videoAspectRatio).coerceIn(160.dp, maxPlayerHeight)
                // Lantai 112dp: tombol play + layar penuh tetap muat pada video yang sangat tinggi.
                val playerWidth = (playerHeight * videoAspectRatio).coerceAtLeast(112.dp).coerceAtMost(maxWidth)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(playerWidth)
                        .height(playerHeight)
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) { controlsVisible = true }
                ) {
                    // Satu PlayerView per pemutar: `factory` hanya jalan sekali, jadi tanpa `key` ganti video membuat tampilan
                    // tetap menempel ke pemutar lama (sudah dilepas) sampai layar penuh menyambungkannya ulang.
                    key(exoPlayer) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = false // the filmstrip below is the real scrubber
                                    inlinePlayerView = this
                                }
                            },
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    // Tombol layar penuh (pojok kanan-atas), ikut memudar bersama tombol play.
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        ReliefIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isFullscreen = true
                                controlsVisible = true
                            },
                            modifier = Modifier
                                .padding(8.dp)
                                .size(40.dp)
                                .background(Color.Black.copy(alpha = 0.45f), shape = androidx.compose.foundation.shape.CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Layar penuh",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Pemanggilan penuh (bukan impor `AnimatedVisibility`): Box ini berada di dalam Column kartu, sehingga ekstensi
                    // ColumnScope.AnimatedVisibility ikut terpilih dan gagal kompilasi.
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        ReliefIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                togglePlay()
                            },
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color.Black.copy(alpha = 0.45f), shape = androidx.compose.foundation.shape.CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Batch 117: slot opsional di antara pratinjau dan baris waktu (Video ke GIF menaruh chip FPS di sini seperti pembanding).
            belowPreview?.invoke()

            // Unified trim control: the filmstrip IS the scrubber. A purple
            // frame sits directly on top of the thumbnail row, its left/right
            // edges are the draggable trim handles — no separate slider
            // underneath. This replaces the old design where the filmstrip
            // was just a read-only preview and a normal Material3 RangeSlider
            // below it was the actual (visually disconnected) control; that
            // mismatch between "where you look" and "where you drag" was the
            // whole complaint.
            val trackHeight = 56.dp
            // Batch 127 (user: handle "kegemukan"): 16dp -> 10dp; titik trim kini TEPI LUAR handle (lihat KDoc TrimHandle).
            val handleWidth = 10.dp
            val density = LocalDensity.current
            var trackWidthPx by remember { mutableFloatStateOf(0f) }
            // Minimum gap between the two handles, in fraction-of-duration —
            // stops them crossing over or collapsing to a zero-length clip.
            val minGapFraction = remember(durationMs) {
                if (durationMs <= 0) 0.05f else (500f / durationMs).coerceIn(0.02f, 0.2f)
            }

            fun pauseIfPlaying() {
                if (isPlaying) {
                    exoPlayer.pause()
                    isPlaying = false
                }
            }

            val latestTrimRange = rememberUpdatedState(trimRange)
            fun scrubTo(x: Float) {
                if (trackWidthPx <= 0f) return
                val r = latestTrimRange.value
                // Batch 127: posisi yang dipilih user sendiri di linimasa -> Play berikutnya melanjutkan dari sini, bukan dari awal potongan.
                playFromTrimStart = false
                seekPreview(((x / trackWidthPx).coerceIn(r.start, r.endInclusive) * durationMs).toLong())
            }

            // FIX (asymmetric edges, reported by user): the trim handles
            // below are drawn as SIBLINGS of the filmstrip Row in this Box,
            // not children of it — so the filmstrip's own `.clip(...)` on
            // its Row never applied to them. Each handle's invisible 48dp
            // touch target is wider than its visible bar, and at the two
            // extremes (fraction 0f / 1f) that made the *visible* bar hang
            // ~8dp past the filmstrip's left/right edge — a lopsided-looking
            // sliver outside the rounded corners on both sides, worse
            // whenever the trim wasn't already at the very start/end.
            // Clipping this whole Box (filmstrip + dim overlays + selection
            // frame + both handles together) to one shared rounded shape
            // makes every layer stop flush at the exact same edge, so nothing
            // in the stack can overhang past what's visually the track.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(10.dp))
                    // Batch 99: ketuk/geser di linimasa memindahkan pratinjau (di dalam rentang trim); posisi TETAP, tak lagi ke-reset.
                    .pointerInput(uri, durationMs) {
                        detectTapGestures(onTap = { offset -> scrubTo(offset.x) })
                    }
                    .pointerInput(uri, durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset -> pauseIfPlaying(); scrubTo(offset.x) },
                            onHorizontalDrag = { change, _ -> change.consume(); scrubTo(change.position.x) }
                        )
                    }
            ) {
                if (filmstrip.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(trackHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .onSizeChanged { trackWidthPx = it.width.toFloat() },
                    ) {
                        filmstrip.forEach { frame ->
                            Image(
                                bitmap = frame.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                        // Slot frame yang belum selesai didecode tetap kosong agar frame yang ada tak melar.
                        repeat(FILMSTRIP_FRAMES - filmstrip.size) { Spacer(Modifier.weight(1f)) }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(trackHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .onSizeChanged { trackWidthPx = it.width.toFloat() }
                    )
                }

                // Dim the parts of the filmstrip that fall outside the selected trim range.
                if (trimRange.start > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(trimRange.start.coerceIn(0f, 1f))
                            .height(trackHeight)
                            .align(Alignment.CenterStart)
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                }
                if (trimRange.endInclusive < 1f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(1f - trimRange.endInclusive.coerceIn(0f, 1f))
                            .height(trackHeight)
                            .align(Alignment.CenterEnd)
                            .background(Color.Black.copy(alpha = 0.55f))
                    )
                }

                if (trackWidthPx > 0f) {
                    Box(
                        modifier = Modifier
                            .absoluteOffset { IntOffset((playheadFraction * trackWidthPx).roundToInt(), 0) }
                            .width(2.dp)
                            .height(trackHeight)
                            .background(Color.White)
                    )
                }

                if (trackWidthPx > 0f) {
                    val accent = MaterialTheme.colorScheme.primary
                    val startX = trimRange.start * trackWidthPx
                    val endX = trimRange.endInclusive * trackWidthPx

                    // Frame around the current selection, flush with the filmstrip.
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(startX.roundToInt(), 0) }
                            .width(with(density) { (endX - startX).coerceAtLeast(0f).toDp() })
                            .height(trackHeight)
                            .border(2.dp, accent, RoundedCornerShape(10.dp))
                    )

                    TrimHandle(
                        isStart = true,
                        fraction = trimRange.start,
                        validRange = 0f..(trimRange.endInclusive - minGapFraction).coerceAtLeast(0f),
                        trackWidthPx = trackWidthPx,
                        selectionWidthPx = endX - startX,
                        handleWidth = handleWidth,
                        trackHeight = trackHeight,
                        color = accent,
                        label = "Batas awal potongan, ${formatSeconds(startMs)}",
                        onDragStart = { pauseIfPlaying() },
                        onFractionChange = { newStart ->
                            onTrimRangeChange(newStart..latestTrimRange.value.endInclusive)
                            playFromTrimStart = true
                            seekPreview((newStart * durationMs).toLong())
                        },
                        // Batch 127: handle dilepas -> frame pratinjau dipastikan tepat di titik trim (selama digeser hanya keyframe terdekat).
                        onDragEnd = { f -> seekPreview((f * durationMs).toLong(), exact = true) }
                    )
                    TrimHandle(
                        isStart = false,
                        fraction = trimRange.endInclusive,
                        validRange = (trimRange.start + minGapFraction).coerceAtMost(1f)..1f,
                        trackWidthPx = trackWidthPx,
                        selectionWidthPx = endX - startX,
                        handleWidth = handleWidth,
                        trackHeight = trackHeight,
                        color = accent,
                        label = "Batas akhir potongan, ${formatSeconds(endMs)}",
                        onDragStart = { pauseIfPlaying() },
                        onFractionChange = { newEnd ->
                            onTrimRangeChange(latestTrimRange.value.start..newEnd)
                            playFromTrimStart = true
                            seekPreview(((newEnd * durationMs).toLong() - 150L).coerceAtLeast(0L))
                        },
                        // Batch 129 (user: delay Play setelah handle akhir dilepas "ganggu banget"): dulu diparkir di frame akhir sehingga Play
                        // harus loncat ke awal lewat seek EXACT (tertunda). Kini diparkir di AWAL potongan: Play instan. Frame di handle akhir
                        // tetap terlihat selama menggeser (keyframe terdekat).
                        onDragEnd = { _ -> seekPreview(startMs, exact = true) }
                    )
                }
            }

            // Batch 99: teks info WAJIB berbobot. Tanpa weight, teks panjang memakan seluruh lebar baris; "Ganti video" terhimpit ke
            // lebar ~0 sehingga hurufnya turun satu-satu (~220dp tinggi): celah raksasa di bawah linimasa + tombol tak terlihat.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val total = formatSeconds(durationMs)
                    Text(
                        if (sourceWidth > 0 && sourceHeight > 0) "${sourceWidth}×${sourceHeight} • $total" else total,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Potong ${formatSeconds(startMs)} — ${formatSeconds(endMs)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPickDifferent() }) {
                    Text("Ganti video", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private tailrec fun android.content.Context.findHostActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * Batch 99: layar penuh SUNGGUHAN utk pratinjau: dialog tanpa tepi + bilah sistem disembunyikan + Activity dikunci landscape bila
 * videonya lebar (Activity menangani configChanges, jadi tak dibuat ulang) + kontrol (keluar, play/pause, slider dalam rentang trim)
 * yang memudar sendiri. Player yang sama dipindahkan ke PlayerView dialog lalu dikembalikan ke kotak saat ditutup.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoFullscreenDialog(
    exoPlayer: ExoPlayer,
    inlineView: PlayerView?,
    landscape: Boolean,
    isPlaying: Boolean,
    startMs: Long,
    endMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = remember(context) { context.findHostActivity() }
    DisposableEffect(activity, landscape) {
        val previous = activity?.requestedOrientation
        if (landscape) activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (activity != null && previous != null) activity.requestedOrientation = previous
        }
    }
    val latestInline = rememberUpdatedState(inlineView)
    var fullView by remember { mutableStateOf<PlayerView?>(null) }
    DisposableEffect(exoPlayer) {
        onDispose { PlayerView.switchTargetView(exoPlayer, fullView, latestInline.value) }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val dialogView = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(dialogView) {
            val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, dialogView) }
            window?.fillPhysicalScreen()
            controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }

        var controlsVisible by remember { mutableStateOf(true) }
        var posMs by remember { mutableLongStateOf(exoPlayer.currentPosition.coerceAtLeast(0L)) }
        LaunchedEffect(exoPlayer) {
            while (true) {
                posMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                kotlinx.coroutines.delay(100)
            }
        }
        LaunchedEffect(isPlaying, controlsVisible) {
            if (isPlaying && controlsVisible) {
                kotlinx.coroutines.delay(2500)
                controlsVisible = false
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { controlsVisible = !controlsVisible }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        PlayerView.switchTargetView(exoPlayer, inlineView, this)
                        fullView = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).safeDrawingPadding()) {
                    ReliefIconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(44.dp)
                            .background(Color.Black.copy(alpha = 0.45f), shape = androidx.compose.foundation.shape.CircleShape)
                    ) {
                        Icon(Icons.Filled.FullscreenExit, contentDescription = "Keluar layar penuh", tint = Color.White)
                    }
                    ReliefIconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                            .background(Color.Black.copy(alpha = 0.45f), shape = androidx.compose.foundation.shape.CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    if (endMs > startMs) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            androidx.compose.material3.Slider(
                                value = posMs.coerceIn(startMs, endMs).toFloat(),
                                onValueChange = { onSeek(it.toLong()); controlsVisible = true },
                                valueRange = startMs.toFloat()..endMs.toFloat()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatSeconds(posMs.coerceIn(startMs, endMs)), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                Text(formatSeconds(endMs), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Satu batas trim yang bisa digeser di atas filmstrip. Batch 127 (user: handle "kegemukan jadi trim sering meleset"):
 * - Titik trim = TEPI LUAR handle (kiri handle awal, kanan handle akhir) = tepi bingkai aksen, jadi yang terlihat = waktu yang dipakai.
 *   Dulu batang 16dp berpusat di titik trim: tepi mana pun yang user lihat meleset +-8dp (~0,5 dtk pada klip 20 dtk).
 * - Batang lebih tipis dan mengecil bila pilihan sangat sempit; zona sentuh = 28dp ke luar + 20dp ke dalam, dan zona ke dalam dibatasi
 *   setengah lebar pilihan sehingga dua zona TAK PERNAH tumpang-tindih. Dulu keduanya kotak 48dp berpusat: saat berdekatan, handle
 *   yang digambar belakangan memenangkan seluruh area tumpang-tindih dan handle satunya tak bisa diambil.
 * - Akumulasi geser terjadi di ruang fraksi lewat `currentFraction`, diisi ulang dari [fraction] tiap awal geser dan dijepit ke
 *   [validRange] yang persis sama dgn yang diterapkan pemanggil, sehingga tak ada overshoot yang harus "dikejar" saat arah dibalik.
 * [onDragEnd] menerima fraksi akhir (dipakai pemanggil untuk seek pratinjau akurat-frame).
 */
@Composable
private fun TrimHandle(
    isStart: Boolean,
    fraction: Float,
    validRange: ClosedFloatingPointRange<Float>,
    trackWidthPx: Float,
    /** Lebar pilihan trim saat ini (px); membatasi lebar batang dan zona sentuh sisi dalam agar dua handle tak bertabrakan. */
    selectionWidthPx: Float,
    handleWidth: Dp,
    trackHeight: Dp,
    color: Color,
    /** Batch 46 (Prioritas 7 — Accessibility): label TalkBack handle ini, mis. "Batas awal potongan, 0:03". */
    label: String,
    onDragStart: () -> Unit,
    onFractionChange: (Float) -> Unit,
    onDragEnd: (Float) -> Unit
) {
    // PERF: state terpanas di layar (ditulis tiap gerak pointer); mutableFloatStateOf menyimpan primitif tanpa alokasi per gerak.
    var currentFraction by remember { mutableFloatStateOf(fraction) }

    // trackWidthPx dan validRange berubah selama hidup handle tanpa geseran berlangsung (lebar lintasan baru mapan setelah layout
    // pertama; validRange bergeser saat handle satunya bergerak). Dibaca lewat rememberUpdatedState agar korutin geser yang sedang
    // jalan selalu melihat nilai terbaru tanpa restart (restart di tengah geseran membuang gerakan jari yang sudah terjadi).
    // Batch 99 (user: posisi/trim video "selalu ke-reset"): `pointerInput(Unit)` menjalankan SATU korutin lama; lambda yang
    // ditangkapnya milik komposisi PERTAMA, jadi `trimRange` di dalamnya basi dan menggeser satu handle mengembalikan handle
    // lainnya ke nilai lama. Semua callback/nilai kini dibaca lewat rememberUpdatedState.
    val latestTrackWidthPx = rememberUpdatedState(trackWidthPx)
    val latestValidRange = rememberUpdatedState(validRange)
    val latestFraction = rememberUpdatedState(fraction)
    val latestOnDragStart = rememberUpdatedState(onDragStart)
    val latestOnFractionChange = rememberUpdatedState(onFractionChange)
    val latestOnDragEnd = rememberUpdatedState(onDragEnd)

    val density = LocalDensity.current
    val halfSelectionPx = (selectionWidthPx / 2f).coerceAtLeast(0f)
    val barWidthPx = minOf(with(density) { handleWidth.toPx() }, halfSelectionPx)
    val outerTouchPx = with(density) { 28.dp.toPx() }
    val innerTouchPx = minOf(with(density) { 20.dp.toPx() }, halfSelectionPx)
    val edgePx = fraction * trackWidthPx
    // Zona sentuh: handle awal [edge - luar, edge + dalam]; handle akhir [edge - dalam, edge + luar]. Batang menempel di sisi dalam tepi.
    val hitLeftPx = if (isStart) edgePx - outerTouchPx else edgePx - innerTouchPx
    val barLeftInHitPx = if (isStart) outerTouchPx else innerTouchPx - barWidthPx
    val barShape = if (isStart) {
        androidx.compose.foundation.shape.AbsoluteRoundedCornerShape(topLeft = 10.dp, bottomLeft = 10.dp, topRight = 2.dp, bottomRight = 2.dp)
    } else {
        androidx.compose.foundation.shape.AbsoluteRoundedCornerShape(topLeft = 2.dp, bottomLeft = 2.dp, topRight = 10.dp, bottomRight = 10.dp)
    }

    Box(
        modifier = Modifier
            // Modifier.offset() mencerminkan offset-x pada layout RTL (app ini `supportsRtl="true"`), sedangkan
            // detectHorizontalDragGestures melaporkan dragAmount dalam ruang piksel fisik. absoluteOffset tak mencerminkan,
            // sesuai ruang koordinat delta geser.
            .absoluteOffset { IntOffset(hitLeftPx.roundToInt(), 0) }
            .width(with(density) { (outerTouchPx + innerTouchPx).toDp() })
            .height(trackHeight)
            .semantics { contentDescription = label }
            // Batch 102 (user: gulir tak merespons di area tertentu): `detectDragGestures` (2D) mengonsumsi seretan ke ARAH MANA PUN
            // begitu lewat touchSlop, sehingga seretan vertikal yg dimulai di handle tak pernah sampai ke gulir halaman.
            // `detectHorizontalDragGestures` hanya mengambil seretan horizontal; vertikal diteruskan ke induk.
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        currentFraction = latestFraction.value
                        latestOnDragStart.value()
                    },
                    onDragEnd = { latestOnDragEnd.value(currentFraction) },
                    onDragCancel = { latestOnDragEnd.value(currentFraction) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val range = latestValidRange.value
                        currentFraction = (currentFraction + dragAmount / latestTrackWidthPx.value)
                            .coerceIn(range.start, range.endInclusive)
                        latestOnFractionChange.value(currentFraction)
                    }
                )
            }
    ) {
        // Batang yang terlihat; tepi luarnya = titik trim, tak pernah melewati batas lintasan (tak perlu koreksi/penjepit lagi).
        Box(
            Modifier
                .absoluteOffset { IntOffset(barLeftInHitPx.roundToInt(), 0) }
                .width(with(density) { barWidthPx.toDp() })
                .height(trackHeight)
                .background(color, barShape),
            contentAlignment = Alignment.Center
        ) {
            // Garis genggam kecil agar handle tak tampak sebagai batang polos.
            Box(
                Modifier
                    .width(2.dp)
                    .height(20.dp)
                    .background(Color.White, RoundedCornerShape(1.dp))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoPickerCard(onPickClick: () -> Unit) {
    // Batch 82: keadaan kosong = titik awal yang jelas (teks Indonesia, efek tekan). Batch 83: kartu TIMBUL + ubin ikon
    // bulat timbul bergradien aksen. Dipakai bersama oleh Resize, GIF, dan Kompres.
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, animationSpec = spring(), label = "pickerScale")
    val spec = LocalDepthSpec.current
    DepthCard(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPickClick() },
        interactionSource = interaction,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Viewfinder(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth().height(148.dp)) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .depthRaised(spec, CircleShape, DepthSize.SMALL)
                        .clip(themedShape(CircleShape))
                        .background(accentGradient()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Movie, contentDescription = null, tint = accentContent(), modifier = Modifier.size(30.dp))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pilih video", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text("Ketuk untuk memilih dari Galeri", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun CustomResolutionDialog(
    initialWidth: Int,
    initialHeight: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    // FIX: No Input Guard. 4K UHD is a hard ceiling — past this, the
    // hardware encoder on low-end devices becomes crash-prone.
    val maxWidth = 3840
    val maxHeight = 2160
    val minDimension = 16

    // UX FIX: previously this seeded the fields with initialWidth/Height
    // even when they were 0 or already outside the 16..4K range (e.g. the
    // very first time Custom is opened, before sourceWidth/Height finished
    // loading, or on a source that's technically bigger than 4K) — the
    // dialog would then open already showing a red error the user hasn't
    // caused anything to trigger. Only pre-fill when the value is actually
    // valid; otherwise start blank and let the user type.
    var widthText by remember { mutableStateOf(if (initialWidth in minDimension..maxWidth) initialWidth.toString() else "") }
    var heightText by remember { mutableStateOf(if (initialHeight in minDimension..maxHeight) initialHeight.toString() else "") }

    val widthValue = widthText.toIntOrNull()
    val heightValue = heightText.toIntOrNull()

    val widthError = when {
        widthText.isEmpty() -> null
        widthValue == null -> "Tidak valid"
        widthValue < minDimension -> "Min ${minDimension}px"
        widthValue > maxWidth -> "Maks ${maxWidth}px (4K)"
        else -> null
    }
    val heightError = when {
        heightText.isEmpty() -> null
        heightValue == null -> "Tidak valid"
        heightValue < minDimension -> "Min ${minDimension}px"
        heightValue > maxHeight -> "Maks ${maxHeight}px (4K)"
        else -> null
    }

    val isValid = widthValue != null && heightValue != null &&
        widthValue in minDimension..maxWidth &&
        heightValue in minDimension..maxHeight

    AlertDialog(
        onDismissRequest = {
            // FIX: Accidental Dismiss. Intentionally left empty — tapping
            // outside must NOT close this dialog and silently discard
            // whatever the user has typed. Only Save/Cancel below can.
        },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = { Text("Resolusi Kustom") },
        text = {
            // FIX: Keyboard Blocks Dialog. imePadding() pushes this content
            // (and the Save/Cancel buttons) up above the keyboard so they
            // never end up hidden on small screens.
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = widthText,
                        onValueChange = { input -> widthText = input.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Lebar") },
                        singleLine = true,
                        isError = widthError != null,
                        supportingText = { widthError?.let { Text(it) } },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { input -> heightText = input.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Tinggi") },
                        singleLine = true,
                        isError = heightError != null,
                        supportingText = { heightError?.let { Text(it) } },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "Maksimal 3840×2160 (4K)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            ReliefTextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val w = widthValue
                    val h = heightValue
                    if (isValid && w != null && h != null) onSave(w, h)
                },
                enabled = isValid
            ) { Text("Simpan") }
        },
        dismissButton = {
            ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDismiss() }) { Text("Batal") }
        }
    )
}

@Composable
private fun CustomBitrateDialog(
    initialKbps: Int?,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var kbpsText by remember { mutableStateOf(initialKbps?.toString() ?: "") }
    val kbpsValue = kbpsText.toIntOrNull()
    val error = when {
        kbpsText.isEmpty() -> null
        kbpsValue == null -> "Tidak valid"
        kbpsValue < VideoResizer.MIN_BITRATE_KBPS -> "Min ${VideoResizer.MIN_BITRATE_KBPS} kbps"
        kbpsValue > VideoResizer.MAX_BITRATE_KBPS -> "Maks ${VideoResizer.MAX_BITRATE_KBPS} kbps"
        else -> null
    }
    val isValid = kbpsValue != null && kbpsValue in VideoResizer.MIN_BITRATE_KBPS..VideoResizer.MAX_BITRATE_KBPS

    AlertDialog(
        onDismissRequest = {
            // Same "accidental dismiss" guard as CustomResolutionDialog:
            // tapping outside must not silently discard a typed value.
        },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = { Text("Bitrate Kustom") },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = kbpsText,
                    onValueChange = { input -> kbpsText = input.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Bitrate video (kbps)") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { error?.let { Text(it) } },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Contoh acuan: 2000–4000 kbps untuk 720p, 4000–8000 kbps untuk 1080p. Semakin rendah, semakin kecil ukuran file tapi semakin turun kualitas gambar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            ReliefTextButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); kbpsValue?.let { if (isValid) onSave(it) } },
                enabled = isValid
            ) { Text("Simpan") }
        },
        dismissButton = {
            ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDismiss() }) { Text("Batal") }
        }
    )
}

/**
 * Alternate entry point into the same quality=CUSTOM/customBitrateKbps
 * state CustomBitrateDialog writes to, just driven by a target file size in
 * MB instead of a raw kbps number — see
 * VideoResizer.requiredBitrateKbpsForTargetSize for the MB -> kbps math.
 */
@Composable
private fun TargetSizeDialog(
    durationMs: Long,
    muteAudio: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var sizeText by remember { mutableStateOf("") }
    val sizeValue = sizeText.toDoubleOrNull()
    val computedKbps = if (sizeValue != null && sizeValue > 0.0 && durationMs > 0) {
        VideoResizer.requiredBitrateKbpsForTargetSize(sizeValue, durationMs, muteAudio)
    } else {
        null
    }
    // requiredBitrateKbpsForTargetSize clamps its result to
    // MIN_BITRATE_KBPS..MAX_BITRATE_KBPS (same floor/ceiling
    // estimateOutputSizeBytes uses) so a bad target can't produce an
    // unusable file — but that means an extreme target (e.g. 1MB for a
    // 10-minute clip) silently returns a *bigger* bitrate than requested,
    // so the real output won't actually land near the size the user typed.
    // Surface that instead of quietly showing a number that looks precise.
    val isClamped = computedKbps == VideoResizer.MIN_BITRATE_KBPS || computedKbps == VideoResizer.MAX_BITRATE_KBPS
    val error = when {
        sizeText.isEmpty() -> null
        sizeValue == null || sizeValue <= 0.0 -> "Tidak valid"
        durationMs <= 0 -> "Pilih video & rentang trim dulu"
        computedKbps == null -> "Ukuran ini terlalu kecil untuk durasi klip ini"
        else -> null
    }

    AlertDialog(
        onDismissRequest = {
            // Same "accidental dismiss" guard as CustomBitrateDialog: tapping
            // outside must not silently discard a typed value.
        },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = { Text("Ukuran Target (MB)") },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = sizeText,
                    onValueChange = { input -> sizeText = input.filter { c -> c.isDigit() || c == '.' }.take(6) },
                    label = { Text("Ukuran file target (MB)") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        when {
                            error != null -> Text(error)
                            isClamped && computedKbps == VideoResizer.MIN_BITRATE_KBPS ->
                                Text("≈ $computedKbps kbps (minimum) — ukuran target terlalu kecil untuk durasi klip ini, hasil akhir akan lebih besar dari target.")
                            isClamped ->
                                Text("≈ $computedKbps kbps (maksimum) — ukuran target ini sudah di atas kualitas tertinggi yang didukung.")
                            computedKbps != null -> Text("≈ $computedKbps kbps untuk durasi klip yang dipilih saat ini.")
                            else -> Text("Contoh: 16 untuk target upload WhatsApp Status/Story.")
                        }
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Perkiraan kasar (asumsi audio ~128 kbps jika tidak dibisukan). Bitrate video dihitung mundur dari ukuran target dibagi durasi klip yang sedang dipilih.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            ReliefTextButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); computedKbps?.let(onSave) },
                enabled = computedKbps != null
            ) { Text("Simpan") }
        },
        dismissButton = {
            ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDismiss() }) { Text("Batal") }
        }
    )
}

/**
 * BatchScreen's counterpart to [TargetSizeDialog] — deliberately simpler:
 * no live "≈ X kbps" preview, since a batch queue can hold videos of
 * different durations and there's no single duration to compute one
 * against here. Just collects the target MB; startBatch() solves MB->kbps
 * separately for each item against that item's own duration.
 */
@Composable
private fun BatchTargetSizeDialog(
    initialMb: Double?,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var sizeText by remember { mutableStateOf(initialMb?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "") }
    val sizeValue = sizeText.toDoubleOrNull()
    val isValid = sizeValue != null && sizeValue > 0.0

    AlertDialog(
        onDismissRequest = { /* accidental-dismiss guard, same as the other dialogs in this file */ },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = { Text("Ukuran Target (MB) — Batch") },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = sizeText,
                    onValueChange = { input -> sizeText = input.filter { c -> c.isDigit() || c == '.' }.take(6) },
                    label = { Text("Ukuran file target per video (MB)") },
                    singleLine = true,
                    isError = sizeText.isNotEmpty() && !isValid,
                    supportingText = {
                        if (sizeText.isNotEmpty() && !isValid) Text("Tidak valid") else Text("Contoh: 16 untuk target upload WhatsApp Status/Story.")
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Berlaku untuk semua video di antrian — bitrate dihitung ulang per video sesuai durasinya masing-masing saat batch diproses, bukan satu bitrate tetap untuk semua.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            ReliefTextButton(
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); sizeValue?.let(onSave) },
                enabled = isValid
            ) { Text("Simpan") }
        },
        dismissButton = {
            ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDismiss() }) { Text("Batal") }
        }
    )
}

// Segmented tab bar ala iOS (pill track + pill aktif ber-gradient) untuk
// mengelompokkan panel setting ResizerScreen. Reuse token visual yang sudah
// ada di file ini (surfaceVariant = track/unselected FilterChip, gradient
// primary→secondary = persis brush tombol CTA "Resize video" di bawah) —
// sengaja tidak menambah warna/komponen baru di luar yang sudah dipakai.
// Tidak pakai API experimental Material3 apapun (bukan FilterChip/TopAppBar),
// jadi tidak butuh @OptIn(ExperimentalMaterial3Api::class).
/**
 * Batch 148: bar tab + isi tab dengan gestur geser. Isi mengikuti jari; lepas melewati 56dp = pindah tab dan isi baru meluncur masuk
 * (tanpa dua isi sekaligus, tanpa jeda kosong). Di tab paling ujung geseran ditahan. Geser vertikal tetap milik gulir halaman.
 */
@Composable
private fun SwipeableTabs(
    selected: ResizerSettingsTab,
    onSelect: (ResizerSettingsTab) -> Unit,
    content: @Composable (ResizerSettingsTab) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val latestSelected by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val tabs = ResizerSettingsTab.entries
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                var dragged = 0f
                fun neighbour(): ResizerSettingsTab? = tabs.getOrNull(tabs.indexOf(latestSelected) + if (dragged < 0f) 1 else -1)
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        dragged += delta
                        val shown = if (neighbour() == null) dragged * 0.2f else dragged
                        scope.launch { offset.snapTo(shown) }
                    },
                    onDragEnd = {
                        val target = neighbour()?.takeIf { kotlin.math.abs(dragged) >= 56.dp.toPx() }
                        val enterFrom = if (dragged < 0f) size.width * 0.25f else -size.width * 0.25f
                        scope.launch {
                            if (target != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                offset.snapTo(enterFrom)
                                latestOnSelect(target)
                            }
                            offset.animateTo(0f, tween(220))
                        }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f, tween(220)) } }
                )
            },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsTabBar(tabs = tabs, selected = selected, onSelect = onSelect)
        // Tinggi minimal: ruang kosong di bawah tab yang pendek tetap bisa digeser.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp)
                .graphicsLayer { translationX = offset.value }
        ) {
            content(selected)
        }
    }
}

@Composable
private fun SettingsTabBar(
    tabs: List<ResizerSettingsTab>,
    selected: ResizerSettingsTab,
    onSelect: (ResizerSettingsTab) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val spec = LocalDepthSpec.current
    val trackShape = themedShape(RoundedCornerShape(16.dp))
    val tabShape = themedShape(RoundedCornerShape(12.dp))
    // Batch 149: posisi tiap tab (x kiri, lebar) utk penanda aktif yang meluncur; geser di bar = penanda mengikuti jari.
    val spans = remember { mutableStateMapOf<ResizerSettingsTab, Pair<Float, Float>>() }
    val center = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestSelected by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onSelect)
    fun centerOf(tab: ResizerSettingsTab): Float? = spans[tab]?.let { it.first + it.second / 2f }
    val selectedCenter = centerOf(selected)
    LaunchedEffect(selected, selectedCenter, dragging) {
        if (selectedCenter == null || dragging) return@LaunchedEffect
        if (placed) center.animateTo(selectedCenter, tween(240)) else center.snapTo(selectedCenter)
        placed = true
    }
    fun follow(x: Float) {
        val first = centerOf(tabs.first()) ?: return
        val last = centerOf(tabs.last()) ?: return
        val clamped = x.coerceIn(first, last)
        scope.launch { center.snapTo(clamped) }
        val nearest = tabs.minByOrNull { kotlin.math.abs((centerOf(it) ?: 0f) - clamped) } ?: return
        if (nearest != latestSelected) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnSelect(nearest)
        }
    }
    // Lebar penanda di posisi [x]: interpolasi lebar dua tab yang mengapitnya.
    fun widthAt(x: Float): Float {
        val points = tabs.mapNotNull { tab -> centerOf(tab)?.let { it to (spans[tab]?.second ?: 0f) } }
        val next = points.indexOfFirst { it.first >= x }
        if (next <= 0) return (if (next == 0) points.firstOrNull() else points.lastOrNull())?.second ?: 0f
        val (x0, w0) = points[next - 1]
        val (x1, w1) = points[next]
        return w0 + (w1 - w0) * ((x - x0) / (x1 - x0))
    }
    // Batch 150: warna teks mengikuti posisi penanda (bukan melompat duluan ke tab tujuan).
    val underPill by remember {
        derivedStateOf {
            if (!placed) latestSelected
            else tabs.minByOrNull { kotlin.math.abs((centerOf(it) ?: 0f) - center.value) } ?: latestSelected
        }
    }
    // Batch 83: jalur tab = LEKUK cekung; tab aktif = tombol TIMBUL di dalam lekuk (teks aksen).
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .depthInset(spec, trackShape)
            .clip(trackShape)
            .padding(5.dp)
    ) {
        val pillWidth = spans[selected]?.second
        if (placed && pillWidth != null) {
            Box(Modifier.matchParentSize()) {
                // Ukuran tetap = tab terpilih; selama meluncur hanya lapisan yang digeser/diskala (tanpa bake baru per frame).
                Box(
                    Modifier
                        .width(with(LocalDensity.current) { pillWidth.toDp() })
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = center.value - pillWidth / 2f
                            scaleX = widthAt(center.value) / pillWidth
                        }
                        .depthRaised(spec, tabShape, DepthSize.SMALL),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Garis bawah ikut di dalam penanda, jadi meluncur bersama.
                    Box(Modifier.padding(bottom = 9.dp).size(width = 18.dp, height = 2.dp).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Mengonsumsi geseran di sini, sehingga [SwipeableTabs] di luarnya tidak ikut bereaksi.
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true; follow(it.x) },
                        onHorizontalDrag = { change, _ -> change.consume(); follow(change.position.x) },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false }
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    modifier = Modifier
                        // Batch 99: lebar sebanding panjang label (bukan sama rata) supaya "Kualitas"/"Overlay" tak terpotong.
                        .weight((tab.label.length + 2).toFloat())
                        .onGloballyPositioned {
                            val span = it.positionInParent().x to it.size.width.toFloat()
                            if (spans[tab] != span) spans[tab] = span
                        }
                        .clip(tabShape)
                        // Batch 74 (Prioritas 7): `selectable` + Role.Tab memberi TalkBack status terpilih/tidak ("tab, terpilih");
                        // perilaku sentuh/ripple/haptic sama persis dengan `clickable` sebelumnya.
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab)
                            }
                        )
                        .heightIn(min = 48.dp)
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                        fontWeight = if (tab == underPill) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (tab == underPill) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible
                    )
                    // Ruang garis bawah; garisnya sendiri digambar di penanda.
                    Spacer(modifier = Modifier.size(width = 18.dp, height = 2.dp))
                  }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> OptionSection(
    title: String,
    options: List<T>,
    labelOf: (T) -> String,
    selected: T,
    onSelect: (T) -> Unit,
    cachedChips: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionRule(title.uppercase())
        DepthChipFlow(spacing = 10.dp, cached = cachedChips) {
            options.forEach { option ->
                val isSelected = option == selected
                DepthChip(
                    selected = isSelected,
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(option) },
                    label = { Text(labelOf(option)) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScreen(
    onBack: () -> Unit,
    onEditAgain: (VideoHistoryEntry, ReeditAction, Uri) -> Unit,
    onEditFailed: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // PERF: VideoHistoryStore.getAll() parses a JSON array out of
    // SharedPreferences and sorts it — real, if small, CPU + I/O work.
    // Seeding this via remember{} ran it synchronously during Studio's
    // first composition, on Main. Starting from an empty list and loading
    // via LaunchedEffect(Unit) on Dispatchers.IO keeps first frame instant;
    // the (very brief) empty-state flash is a fair trade for never
    // blocking a frame on disk I/O.
    var entries by remember { mutableStateOf<List<VideoHistoryEntry>>(emptyList()) }
    // Batch 148: keadaan kosong baru tampil setelah muat pertama selesai (tak berkedip sebelum daftar muncul).
    var hasLoaded by remember { mutableStateOf(false) }

    // Sweep-select (Batch 41): long-press any card to enter multi-select
    // mode, tap more cards to add/remove, then bulk-delete via the top
    // bar. selectedIds keyed by VideoHistoryEntry.id (String).
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    fun exitSelection() { selectionMode = false; selectedIds = emptySet() }
    fun toggleSelected(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) selectionMode = false
    }

    // Batch 130 (user: Riwayat masih menyimpan berkas yang sudah dihapus lewat app lain): daftar dimuat ulang setiap Activity kembali
    // ke depan (ON_RESUME; observer baru juga menerima event susulan, jadi ini sekaligus muat awal). Sebelum dibaca, entri yang salinan
    // Galerinya sudah dihapus app lain dibuang (VideoHistoryStore.pruneMissingGalleryCopies) -- tanpa itu kartu tetap tampil karena
    // salinan privat di cache app masih ada. Semua I/O di Dispatchers.IO; hasil yang sama tak diganti agar kartu tak recompose.
    var reloadTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) reloadTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(reloadTick) {
        // Tampilkan daftar tersimpan dulu; pemeriksaan salinan Galeri (query + buka berkas per entri) menyusul.
        var loaded = withContext(Dispatchers.IO) { VideoHistoryStore.getAll(context) }
        if (loaded != entries) entries = loaded
        hasLoaded = true
        val pruned = withContext(Dispatchers.IO) { VideoHistoryStore.pruneMissingGalleryCopies(context) }
        if (pruned > 0) {
            loaded = withContext(Dispatchers.IO) { VideoHistoryStore.getAll(context) }
            entries = loaded
        }
        // Entri terpilih yang baru dibuang tak boleh tersisa di pilihan (jumlah/aksi massal memakai selectedIds).
        val liveIds = HashSet<String>()
        for (entry in loaded) liveIds.add(entry.id)
        if (selectedIds.any { it !in liveIds }) {
            selectedIds = selectedIds.intersect(liveIds)
            if (selectedIds.isEmpty()) selectionMode = false
        }
    }

    // UX FIX: Accidental Delete. Tapping the trash icon used to delete the
    // video + thumbnail file immediately and permanently — a single
    // mis-tap in a scrolling list had no way back. Now it just marks a
    // pending entry and a confirmation dialog does the actual delete.
    var pendingDeleteEntry by remember { mutableStateOf<VideoHistoryEntry?>(null) }
    pendingDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            title = { Text("Hapus video ini?") },
            text = { Text("Video dan file hasil resize akan dihapus permanen dan tidak bisa dikembalikan.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    pendingDeleteEntry = null
                    scope.launch {
                        withContext(Dispatchers.IO) { VideoHistoryStore.deleteWithFiles(context, entry) }
                        entries = withContext(Dispatchers.IO) { VideoHistoryStore.getAll(context) }
                    }
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pendingDeleteEntry = null }) { Text("Batal") }
            }
        )
    }

    // Bulk delete (sweep-select, Batch 41) — same pending+confirm pattern
    // as single delete above, so a mis-tap on the bulk delete icon can't
    // wipe the selection permanently either.
    var pendingBulkDelete by remember { mutableStateOf(false) }
    if (pendingBulkDelete) {
        AlertDialog(
            onDismissRequest = { pendingBulkDelete = false },
            title = { Text("Hapus ${selectedIds.size} video ini?") },
            text = { Text("Video dan file hasil resize yang dipilih akan dihapus permanen dan tidak bisa dikembalikan.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val toDelete = entries.filter { it.id in selectedIds }
                    pendingBulkDelete = false
                    exitSelection()
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            toDelete.forEach { VideoHistoryStore.deleteWithFiles(context, it) }
                        }
                        entries = withContext(Dispatchers.IO) { VideoHistoryStore.getAll(context) }
                    }
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pendingBulkDelete = false }) { Text("Batal") }
            }
        )
    }

    // Batch 131 (user: "Edit ulang" jangan cuma bisa resize, dan hasilnya tak boleh menimpa berkas sebelumnya): "Edit ulang" membuka lembar
    // pilihan (Resize/Kompres/Video ke GIF, dari hasil entri atau dari video sumber). Sumber dipastikan masih bisa diputar SEBELUM layar
    // tujuan dibuka; hasil yang hilang -> toast dan tetap di Riwayat, video sumber yang hilang -> alur lama (onEditFailed).
    var reeditEntry by remember { mutableStateOf<VideoHistoryEntry?>(null) }
    reeditEntry?.let { entry ->
        ReeditSheet(
            entry = entry,
            onDismiss = { reeditEntry = null },
            onPick = { action ->
                reeditEntry = null
                scope.launch {
                    val uri = if (action.usesResult) {
                        resolveHistoryResultUri(context, entry)
                    } else {
                        Uri.parse(entry.sourceUri).takeIf { withContext(Dispatchers.IO) { isVideoPlayable(context, it) } }
                    }
                    when {
                        uri != null -> onEditAgain(entry, action, uri)
                        action.usesResult -> android.widget.Toast.makeText(
                            context,
                            "Berkas hasil tidak ditemukan (mungkin sudah dihapus/dipindah).",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        else -> onEditFailed()
                    }
                }
            }
        )
    }

    // Batch 103: dialog detail entri (diminta dari ketuk kartu atau menu "Lainnya" -> "Detail").
    var detailEntry by remember { mutableStateOf<VideoHistoryEntry?>(null) }
    detailEntry?.let { entry -> HistoryDetailDialog(entry = entry, onDismiss = { detailEntry = null }) }

    // FIX: Broken System Back Navigation.
    // Screen.STUDIO has no real back-stack entry, so a system back gesture
    // falls through to the Activity and finishes it. This intercepts that
    // gesture and routes it back to Screen.MAIN instead.
    androidx.activity.compose.BackHandler(enabled = true) {
        if (selectionMode) exitSelection() else onBack()
    }

    var viewerId by remember { mutableStateOf<String?>(null) }
    fun actionsFor(entry: VideoHistoryEntry) = HistoryEntryActions(
        onShowDetail = { detailEntry = entry },
        onEditAgain = {
            viewerId = null
            if (entry.kind == "GIF_COMPRESS") {
                // Jalur lama (Batch 57: "Kompres GIF" dihapus): sumbernya berkas GIF, bukan video -> pemeriksaan gagal dan jatuh ke onEditFailed (aman).
                scope.launch {
                    val source = Uri.parse(entry.sourceUri)
                    val stillPlayable = withContext(Dispatchers.IO) { isVideoPlayable(context, source) }
                    if (stillPlayable) onEditAgain(entry, ReeditAction.RESIZE_SAME, source) else onEditFailed()
                }
            } else {
                reeditEntry = entry
            }
        },
        onShare = {
            val publicUri = entry.publicUri
            if (entry.kind == "GIF" || entry.kind == "GIF_COMPRESS") {
                if (publicUri != null) {
                    shareGifUri(context, Uri.parse(publicUri))
                } else {
                    shareGifFile(context, File(entry.outputFilePath))
                }
            } else if (publicUri != null) {
                shareVideoUri(context, Uri.parse(publicUri))
            } else {
                shareVideo(context, File(entry.outputFilePath))
            }
        },
        onOpenInGallery = entry.publicUri?.let { uriString ->
            {
                if (entry.kind == "GIF" || entry.kind == "GIF_COMPRESS") {
                    openGifInGallery(context, Uri.parse(uriString))
                } else {
                    openInGallery(context, Uri.parse(uriString))
                }
            }
        },
        onCopyName = { copyHistoryName(context, entry) },
        onDelete = { pendingDeleteEntry = entry }
    )

    // Batch 102: state daftar diangkat supaya seretan di header ikut menggulir daftar (LazyListState memakai konvensi tanda yg sama
    // dgn ScrollState -> `reverseDirection = true`); padding 16dp pindah ke `contentPadding` (dulu di luar -> pita mati di tepi).
    val studioListState = rememberLazyListState()
    val studioGridState = rememberLazyGridState()
    val historyPrefs = remember { context.getSharedPreferences("video_resizer_prefs", android.content.Context.MODE_PRIVATE) }
    var gridMode by remember { mutableStateOf(historyPrefs.getBoolean(KEY_HISTORY_GRID, false)) }
    // Isi grid: judul tanggal (String) diikuti entri hari itu; daftar sudah terurut terbaru dulu.
    val gridRows: List<Any> = remember(entries) {
        entries.groupBy { historyDayLabel(it.createdAt) }.flatMap { (day, items) -> listOf<Any>(day) + items }
    }
    fun toggleGridMode() {
        // Entri teratas tetap sama setelah beralih; dicocokkan lewat id karena grid punya judul tanggal tambahan.
        val visible = if (gridMode) {
            studioGridState.layoutInfo.visibleItemsInfo.map { it.key }
        } else {
            studioListState.layoutInfo.visibleItemsInfo.map { it.key }
        }
        val anchor = entries.firstOrNull { it.id in visible }
        val atTop = "header" in visible || anchor == null || anchor == entries.firstOrNull()
        gridMode = !gridMode
        historyPrefs.edit().putBoolean(KEY_HISTORY_GRID, gridMode).apply()
        scope.launch {
            if (gridMode) {
                studioGridState.scrollToItem(if (atTop) 0 else gridRows.indexOf(anchor as Any).coerceAtLeast(0))
            } else {
                studioListState.scrollToItem(if (atTop) 0 else entries.indexOf(anchor) + 1)
            }
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        topBar = {
            TopAppBar(
                modifier = Modifier.scrollable(
                    if (gridMode) studioGridState else studioListState,
                    Orientation.Vertical,
                    reverseDirection = true
                ),
                title = {
                    Text(
                        if (selectionMode) "${selectedIds.size} dipilih" else "Riwayat",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    ReliefIconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (selectionMode) exitSelection() else onBack()
                    }) {
                        Icon(
                            if (selectionMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (selectionMode) "Batal pilih" else "Kembali"
                        )
                    }
                },
                actions = {
                    if (!selectionMode && entries.isNotEmpty()) {
                        ReliefIconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            toggleGridMode()
                        }) {
                            Icon(
                                if (gridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                contentDescription = if (gridMode) "Beralih ke tampilan daftar" else "Beralih ke tampilan grid"
                            )
                        }
                    }
                    if (selectionMode) {
                        ReliefIconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIds = if (selectedIds.size == entries.size) emptySet() else entries.map { it.id }.toSet()
                        }) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Pilih semua")
                        }
                        // Batch 103: bagikan semua entri terpilih sekaligus (ACTION_SEND_MULTIPLE).
                        ReliefIconButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                shareHistoryEntries(context, entries.filter { it.id in selectedIds })
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Bagikan yang dipilih")
                        }
                        ReliefIconButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); pendingBulkDelete = true }
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Hapus yang dipilih", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        if (entries.isEmpty()) {
            Column(
                modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
            ) {
                if (hasLoaded) {
                    val accent = MaterialTheme.colorScheme.primary
                    Viewfinder(color = accent, modifier = Modifier.size(width = 200.dp, height = 140.dp)) {
                        Box(Modifier.size(48.dp).drawBehind { drawHistorySignature(accent) })
                    }
                    Text(
                        "Belum ada video yang diproses. Hasil resize akan muncul di sini.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val entryItem: @Composable (VideoHistoryEntry) -> Unit = { entry ->
                StudioEntryCard(
                    entry = entry,
                    grid = gridMode,
                    selectionMode = selectionMode,
                    isSelected = entry.id in selectedIds,
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectionMode = true
                        toggleSelected(entry.id)
                    },
                    onToggleSelect = { toggleSelected(entry.id) },
                    onOpen = { viewerId = entry.id },
                    actions = actionsFor(entry)
                )
            }
            val headerText = "${entries.size} HASIL TERSIMPAN"
            if (gridMode) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(HISTORY_TILE_MIN_DP.dp),
                    state = studioGridState,
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        count = gridRows.size,
                        key = { index -> (gridRows[index] as? VideoHistoryEntry)?.id ?: "day-${gridRows[index]}" },
                        span = { index -> GridItemSpan(if (gridRows[index] is String) maxLineSpan else 1) },
                        contentType = { index -> if (gridRows[index] is String) "day" else "tile" }
                    ) { index ->
                        when (val row = gridRows[index]) {
                            is VideoHistoryEntry -> entryItem(row)
                            else -> Text(
                                row.toString(),
                                color = MaterialTheme.colorScheme.onBackground,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = studioListState,
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "header", contentType = "header") { SectionRule(headerText) }
                    // Batch 103: contentType seragam -> Compose memakai ulang node kartu antar-entri saat menggulir.
                    items(entries, key = { it.id }, contentType = { "entry" }) { entryItem(it) }
                }
            }
        }
    }
    viewerId?.let { id ->
        HistoryViewer(
            entries = entries,
            startId = id,
            thumbnailFor = { historyThumbCache.get(it) },
            actionsFor = ::actionsFor,
            onDismiss = { viewerId = null }
        )
    }
}

/**
 * Aksi hasil ekspor (Resize, GIF, Kompres). Alurnya pratinjau di dalam app dulu (penampil yang sama dengan Riwayat); Galeri perangkat
 * dibuka dari sana lewat "Lainnya". Selesai ekspor hanya diumumkan lewat lembar bawah (sekali per hasil); pratinjau dibuka oleh user.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ExportResultActions(
    outputFile: File,
    onShare: () -> Unit,
    onDeleted: () -> Unit,
    extra: @Composable () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var preview by remember(outputFile) { mutableStateOf<VideoHistoryEntry?>(null) }
    var announced by rememberSaveable(outputFile.absolutePath) { mutableStateOf(false) }
    var finished by remember(outputFile) { mutableStateOf<VideoHistoryEntry?>(null) }
    var sizeBytes by remember(outputFile) { mutableLongStateOf(0L) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDetail by remember(outputFile) { mutableStateOf(false) }
    var confirmDelete by remember(outputFile) { mutableStateOf(false) }

    suspend fun findEntry(): VideoHistoryEntry? = withContext(Dispatchers.IO) {
        VideoHistoryStore.getAll(context).firstOrNull { it.outputFilePath == outputFile.absolutePath }
    }
    LaunchedEffect(outputFile) {
        if (!announced) {
            sizeBytes = withContext(Dispatchers.IO) { outputFile.length() }
            finished = findEntry()
            announced = true
        }
    }

    finished?.let { done ->
        ModalBottomSheet(onDismissRequest = { finished = null }, sheetState = sheetState) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                Text("Ekspor selesai", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(formatFileSize(sizeBytes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ReliefButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        // Lembar turun dulu, baru pratinjau naik: peralihannya terlihat, tidak melompat.
                        scope.launch {
                            sheetState.hide()
                            finished = null
                            preview = done
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Lihat pratinjau") }
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        sheetState.hide()
                        finished = null
                    }
                }) { Text("Nanti saja") }
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReliefButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                val entry = findEntry()
                if (entry != null) {
                    preview = entry
                } else {
                    android.widget.Toast.makeText(context, "Pratinjau tidak tersedia untuk hasil ini.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }) { Text("Pratinjau hasil") }
        ReliefOutlinedButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onShare() }) { Text("Bagikan") }
        extra()
    }

    val entry = preview ?: return
    HistoryViewer(
        entries = listOf(entry),
        startId = entry.id,
        thumbnailFor = { null },
        actionsFor = {
            HistoryEntryActions(
                onShare = onShare,
                // Pengaturan masih ada di layar editor: cukup tutup pratinjau.
                onEditAgain = { preview = null },
                onOpenInGallery = entry.publicUri?.let { uriString ->
                    {
                        if (entry.kind == "GIF") {
                            openGifInGallery(context, Uri.parse(uriString))
                        } else {
                            openInGallery(context, Uri.parse(uriString))
                        }
                    }
                },
                onShowDetail = { showDetail = true },
                onCopyName = { copyHistoryName(context, entry) },
                onDelete = { confirmDelete = true }
            )
        },
        onDismiss = { preview = null }
    )
    if (showDetail) HistoryDetailDialog(entry = entry, onDismiss = { showDetail = false })
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus hasil ini?") },
            text = { Text("Entri Riwayat dan berkas hasil di dalam app akan dihapus permanen. Salinan di Galeri tidak ikut terhapus.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    confirmDelete = false
                    preview = null
                    scope.launch {
                        withContext(Dispatchers.IO) { VideoHistoryStore.deleteWithFiles(context, entry) }
                        onDeleted()
                    }
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); confirmDelete = false }) { Text("Batal") }
            }
        )
    }
}

/**
 * Batch 131: true bila [uri] bisa dibuka dan berdurasi > 0. PERF: setDataSource()/extractMetadata() = blocking I/O -> panggil dari
 * Dispatchers.IO (Main tak terblokir).
 */
private fun isVideoPlayable(context: android.content.Context, uri: Uri): Boolean {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) > 0
    } catch (_: Exception) {
        false
    } finally {
        retriever.release()
    }
}

/**
 * Batch 131: Uri berkas HASIL [entry] yang masih bisa diputar. Salinan Galeri didahulukan (tahan pembersihan cache; menghapus entri
 * Riwayat lain tak menyentuhnya), lalu berkas privat. null = tak ada yang bisa dibuka. Hanya MEMBACA: tak pernah menulis/mengganti berkas.
 */
private suspend fun resolveHistoryResultUri(context: android.content.Context, entry: VideoHistoryEntry): Uri? = withContext(Dispatchers.IO) {
    val privateFile = File(entry.outputFilePath).takeIf { it.isFile && it.length() > 0L }
    listOfNotNull(entry.publicUri?.let { Uri.parse(it) }, privateFile?.let { Uri.fromFile(it) })
        .firstOrNull { isVideoPlayable(context, it) }
}

private fun reeditIcon(action: ReeditAction): ImageVector = when (action) {
    ReeditAction.RESIZE_SAME -> Icons.Filled.Edit
    ReeditAction.RESULT_RESIZE, ReeditAction.SOURCE_RESIZE -> Icons.Filled.Crop
    ReeditAction.RESULT_COMPRESS, ReeditAction.SOURCE_COMPRESS -> Icons.Filled.Compress
    ReeditAction.GIF_SAME, ReeditAction.RESULT_GIF, ReeditAction.SOURCE_GIF -> Icons.Filled.Gif
}

/** Batch 131: lembar pilihan "Edit ulang" Riwayat; daftar pilihan = [ReeditAction.forKind]. Pola lembar sama dgn panel Simpan GIF (tanpa efek visual tambahan). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReeditSheet(entry: VideoHistoryEntry, onDismiss: () -> Unit, onPick: (ReeditAction) -> Unit) {
    val haptic = LocalHapticFeedback.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Edit ulang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Hasil edit ulang disimpan sebagai berkas BARU. Berkas ini tidak diubah atau ditimpa.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ReeditAction.forKind(entry.kind).forEach { action ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = action.label, role = Role.Button) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPick(action)
                        }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(reeditIcon(action), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(action.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        Text(action.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Batch 103: cache thumbnail Riwayat (LRU ~8MB, kunci = id entri). Tanpa ini tiap kartu yang masuk lagi saat menggulir mendecode ulang JPEG dari disk. */
private val historyThumbCache = object : android.util.LruCache<String, Bitmap>(16 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
}

/**
 * Batch 103: tiga baris ringkas kartu Riwayat. Batch 134: baris-barisnya TIDAK lagi dibatasi satu baris (dulu `maxLines = 1` + "…"
 * memotong judul/detail panjang); teks membungkus penuh, jadi tinggi kartu mengikuti isi dan bake kedalaman dibuat per tinggi yang muncul.
 */
private class HistoryLabels(val title: String, val subtitle: String, val detail: String)

private fun historyEntryLabels(entry: VideoHistoryEntry): HistoryLabels {
    val subtitle = "Durasi: ${formatSeconds(entry.trimEndMs - entry.trimStartMs)}" + if (entry.muteAudio) " • Tanpa audio" else ""
    if (entry.kind == "GIF" || entry.kind == "GIF_COMPRESS") {
        // GIF/GIF_COMPRESS tak punya bidang khusus resize (aspek/resolusi/rotasi/kualitas/watermark/caption/flip/fps): pipeline-nya
        // lain (GifExporter/GifCompressor), jadi yang ditampilkan adalah pengaturan yang memang berlaku.
        val title = listOfNotNull(
            if (entry.kind == "GIF_COMPRESS") "GIF Terkompresi" else "GIF",
            if (entry.gifFps > 0) "${entry.gifFps} fps" else null,
            if (entry.gifWidthPx > 0) "${entry.gifWidthPx}px" else null
        ).joinToString(" • ")
        return HistoryLabels(title, subtitle, if (entry.kind == "GIF_COMPRESS") "Hasil kompres GIF" else "Dikonversi dari video")
    }
    val aspectLabel = AspectRatioOption.ENTRIES.firstOrNull { it.name == entry.aspectRatioName }?.label ?: entry.aspectRatioName
    val resLabel = ResolutionOption.ENTRIES.firstOrNull { it.name == entry.resolutionName }?.label ?: entry.resolutionName
    val rotLabel = RotationOption.ENTRIES.firstOrNull { it.name == entry.rotationName }?.label ?: entry.rotationName
    val qualityOpt = QualityOption.ENTRIES.firstOrNull { it.name == entry.qualityName } ?: QualityOption.ORIGINAL
    val flipOpt = FlipOption.ENTRIES.firstOrNull { it.name == entry.flipName } ?: FlipOption.NONE
    val frameRateOpt = FrameRateOption.ENTRIES.firstOrNull { it.name == entry.frameRateName } ?: FrameRateOption.ORIGINAL
    val detail = listOfNotNull(
        if (qualityOpt != QualityOption.ORIGINAL) {
            "Kualitas: " + if (qualityOpt == QualityOption.CUSTOM && entry.customBitrateKbps != null) "${entry.customBitrateKbps} kbps" else qualityOpt.label
        } else {
            null
        },
        if (!entry.watermarkUri.isNullOrEmpty()) "Watermark" else null,
        if (!entry.captionText.isNullOrBlank()) "Caption" else null,
        if (flipOpt != FlipOption.NONE) "Flip ${flipOpt.label}" else null,
        if (frameRateOpt != FrameRateOption.ORIGINAL) frameRateOpt.label else null
    ).joinToString(" • ").ifEmpty { "Pengaturan standar" }
    return HistoryLabels("$aspectLabel • $resLabel" + if (rotLabel != "0°") " • $rotLabel" else "", subtitle, detail)
}

/**
 * Batch 103: satu aksi kartu Riwayat (ikon di atas label). Dulu tiga `TextButton` di dalam `horizontalScroll` + ikon hapus di luarnya:
 * pada layar sempit "Bagikan" terpotong ikon hapus. Kini keempat aksi berbagi lebar sama (`weight` oleh pemanggil) -> tak ada kliping.
 */
@Composable
private fun HistoryAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val color = if (enabled) tint else tint.copy(alpha = 0.38f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        // Batch 134: label aksi (4 slot sama lebar) = satu baris dikecilkan sampai muat, tinggi kartu tetap seragam; tak dipotong "…".
        FitText(label, color = color, style = MaterialTheme.typography.labelMedium)
    }
}

/** Ubin grid seragam: thumbnail persegi polos dengan lencana kecil (GIF / durasi). Ketuk = pratinjau, tekan-lama = mode pilih. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryGridTile(
    entry: VideoHistoryEntry,
    thumb: Bitmap?,
    description: String,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val scrim = Color.Black.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClickLabel = if (selectionMode) "Pilih" else "Buka pratinjau",
                onClick = onClick,
                onLongClickLabel = "Pilih beberapa",
                onLongClick = onLongPress
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (thumb != null) {
            Image(
                bitmap = remember(thumb) { thumb.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            if (entry.kind.startsWith("GIF")) "GIF" else clockLabel(entry.trimEndMs - entry.trimStartMs),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(shadow = TileLabelShadow),
            modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 8.dp, vertical = 6.dp)
        )
        if (selectionMode) {
            if (isSelected) Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)))
            Icon(
                if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Terpilih" else "Belum dipilih",
                tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(scrim, CircleShape).size(24.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudioEntryCard(
    entry: VideoHistoryEntry,
    grid: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onLongPress: () -> Unit,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    actions: HistoryEntryActions
) {
    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // Batch 44: thumbnail didecode turun-sampel (bukan resolusi penuh). Batch 103: hasilnya di-cache (historyThumbCache) agar kartu yang
    // masuk lagi saat menggulir langsung tampil tanpa decode ulang/kedip ikon. Sengaja tanpa `.recycle()` manual (lihat catatan Batch 44).
    var thumb by remember(entry.id) { mutableStateOf<Bitmap?>(historyThumbCache.get(entry.id)) }
    LaunchedEffect(entry.id) {
        if (thumb == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { loadHistoryThumbnail(context, entry, HISTORY_THUMB_PX) }.getOrNull()
            }
            if (loaded != null) historyThumbCache.put(entry.id, loaded)
            thumb = loaded
        }
    }
    val labels = remember(entry) { historyEntryLabels(entry) }
    var menuOpen by remember { mutableStateOf(false) }

    if (grid) {
        HistoryGridTile(
            entry = entry,
            thumb = thumb,
            description = "${labels.title}, ${labels.subtitle}",
            selectionMode = selectionMode,
            isSelected = isSelected,
            onClick = { if (selectionMode) onToggleSelect() else onOpen() },
            onLongPress = onLongPress
        )
        return
    }

    // Batch 106 (user: Riwayat berat di GPU): kartu (quad bake + thumbnail + teks + 4 aksi ber-klip) dirender SEKALI ke tekstur;
    // tiap frame gulir hanya 1 quad per kartu. Margin = jangkauan bayangan kartu agar tak terpotong batas layer.
    GpuCachedLayer(margin = depthCardLayerMargin(), modifier = Modifier.fillMaxWidth()) {
        DepthCard(
            // Batch 83: entri terpilih = CEKUNG (tertekan), tak terpilih = TIMBUL.
            inset = isSelected,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { if (selectionMode) onToggleSelect() else onOpen() },
                    // Batch 74 (Prioritas 7): aksi tekan-lama (masuk mode pilih) kini terdengar di TalkBack.
                    onLongClickLabel = "Pilih beberapa",
                    onLongClick = onLongPress
                )
        ) {
            Column(modifier = Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectionMode) {
                        Icon(
                            if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Terpilih" else "Belum dipilih",
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = thumb
                        if (bmp != null) {
                            Image(
                                bitmap = remember(bmp) { bmp.asImageBitmap() },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                if (entry.kind == "GIF" || entry.kind == "GIF_COMPRESS") Icons.Filled.Gif else Icons.Filled.Movie,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            labels.title,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            labels.subtitle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            labels.detail,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Batch 103: baris aksi selebar kartu, 4 slot sama lebar (Buka, Bagikan, Edit ulang, Lainnya). Dulu terpotong + opsi minim.
                // Batch 148: garis rambut memisahkan informasi dari aksi.
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HistoryAction(
                        icon = Icons.Filled.PlayArrow,
                        label = "Buka",
                        enabled = !selectionMode,
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpen() },
                        modifier = Modifier.weight(1f)
                    )
                    HistoryAction(
                        icon = Icons.Filled.Share,
                        label = "Bagikan",
                        enabled = !selectionMode,
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.onShare() },
                        modifier = Modifier.weight(1f)
                    )
                    HistoryAction(
                        icon = Icons.Filled.Edit,
                        label = "Edit ulang",
                        enabled = !selectionMode,
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); actions.onEditAgain() },
                        modifier = Modifier.weight(1f)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        HistoryAction(
                            icon = Icons.Filled.MoreVert,
                            label = "Lainnya",
                            enabled = !selectionMode,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); menuOpen = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                modifier = Modifier.reliefPress(RoundedCornerShape(8.dp)),
                                text = { Text("Detail") },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = { menuOpen = false; actions.onShowDetail() }
                            )
                            DropdownMenuItem(
                                modifier = Modifier.reliefPress(RoundedCornerShape(8.dp)),
                                text = { Text("Salin nama berkas") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = { menuOpen = false; actions.onCopyName() }
                            )
                            DropdownMenuItem(
                                modifier = Modifier.reliefPress(RoundedCornerShape(8.dp)),
                                text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; actions.onDelete() }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Batch 103: dialog detail entri Riwayat (nama, ukuran, tanggal, durasi, pengaturan, lokasi). Ukuran dibaca di Dispatchers.IO. */
@Composable
private fun HistoryDetailDialog(entry: VideoHistoryEntry, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val labels = remember(entry) { historyEntryLabels(entry) }
    val sizeText by produceState("Menghitung…", entry.id) {
        value = withContext(Dispatchers.IO) {
            val file = File(entry.outputFilePath)
            val bytes = when {
                file.exists() -> file.length()
                entry.publicUri != null -> runCatching {
                    context.contentResolver.openFileDescriptor(Uri.parse(entry.publicUri), "r")?.use { it.statSize }
                }.getOrNull() ?: -1L
                else -> -1L
            }
            if (bytes >= 0L) android.text.format.Formatter.formatShortFileSize(context, bytes) else "Tidak diketahui (file tidak ditemukan)"
        }
    }
    val createdText = remember(entry.createdAt) {
        java.text.SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(java.util.Date(entry.createdAt))
    }
    val kindText = when (entry.kind) {
        "GIF" -> "GIF"
        "GIF_COMPRESS" -> "GIF Terkompresi"
        else -> "Video"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detail") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HistoryDetailRow("Nama berkas", File(entry.outputFilePath).name)
                HistoryDetailRow("Jenis", kindText)
                HistoryDetailRow("Ukuran", sizeText)
                HistoryDetailRow("Dibuat", createdText)
                HistoryDetailRow("Durasi", formatSeconds(entry.trimEndMs - entry.trimStartMs) + if (entry.muteAudio) " • Tanpa audio" else "")
                HistoryDetailRow("Pengaturan", labels.title + " • " + labels.detail)
                HistoryDetailRow(
                    "Lokasi",
                    if (entry.publicUri != null) "Tersimpan di Galeri" else "Hanya di penyimpanan aplikasi (belum ada salinan Galeri)"
                )
            }
        },
        confirmButton = { ReliefTextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}

@Composable
private fun HistoryDetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Batch 103: salin nama berkas hasil ke clipboard. */
private fun copyHistoryName(context: android.content.Context, entry: VideoHistoryEntry) {
    val name = File(entry.outputFilePath).name
    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("Nama berkas", name))
    android.widget.Toast.makeText(context, "Nama berkas disalin.", android.widget.Toast.LENGTH_SHORT).show()
}

/**
 * Batch 103: bagikan beberapa entri sekaligus (mode pilih). Memakai salinan publik (content://) bila ada, selain itu FileProvider atas
 * file privat; entri yang filenya sudah tak ada dilewati. Satu entri -> ACTION_SEND, lebih -> ACTION_SEND_MULTIPLE.
 */
private fun shareHistoryEntries(context: android.content.Context, entries: List<VideoHistoryEntry>) {
    val uris = ArrayList<Uri>()
    var anyGif = false
    var anyVideo = false
    entries.forEach { e ->
        val uri = e.publicUri?.let { Uri.parse(it) }
            ?: File(e.outputFilePath).takeIf { it.exists() }?.let { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }
        if (uri != null) {
            uris.add(uri)
            if (e.kind == "GIF" || e.kind == "GIF_COMPRESS") anyGif = true else anyVideo = true
        }
    }
    if (uris.isEmpty()) {
        android.widget.Toast.makeText(context, "File yang dipilih tidak ditemukan (mungkin cache sudah dibersihkan).", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    val mime = when {
        anyGif && anyVideo -> "*/*"
        anyGif -> "image/gif"
        else -> "video/*"
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) }
    }
    intent.type = mime
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Bagikan hasil"))
}

/**
 * Runs the resize, then handles its result.
 *
 * IMPORTANT: [androidx.media3.transformer.Transformer.Listener.onCompleted]
 * fires on the Main thread (Transformer requires a Looper-backed thread to
 * build on, which in practice is always the UI thread here). Everything
 * downstream of a successful export — copying the output file into the
 * public Movies collection, decoding+compressing a JPEG thumbnail, and
 * writing to history — used to run directly inside that Main-thread
 * callback. For a large 1080p export those are each real, unbounded I/O
 * work; stacked together on the UI thread, a big enough file was enough to
 * blow past Android's input-dispatch timeout and trigger an ANR, every
 * single time an export finished. `scope` (the caller's
 * `rememberCoroutineScope()`, tied to that composable's lifecycle) is what
 * lets this hop to [Dispatchers.IO] for that work and only return to Main
 * to call [onDone], which touches Compose state.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun runResize(
    context: android.content.Context,
    scope: CoroutineScope,
    request: ResizeRequest,
    thumbnailFile: File? = null,
    onProgress: (Int) -> Unit = {},
    onDone: (message: String, resultFile: File?, galleryUri: Uri?) -> Unit
): androidx.media3.transformer.Transformer? {
    return VideoResizer(context).resize(
        request,
        onProgress = onProgress,
        onDone = { result ->
            when (result) {
                is ResizeResult.Success -> {
                    // Everything here is file I/O / CPU-bound work with no
                    // suspension points of its own — the whole block moves
                    // to Dispatchers.IO as one unit rather than hopping
                    // dispatchers between each step.
                    scope.launch {
                        val (message, resultFile, galleryUri) = withContext(Dispatchers.IO) {
                            val displayName = result.outputFile.name
                            val publicUri = PublicMovieExporter.publish(context, result.outputFile, displayName)
                            val message = if (publicUri != null) {
                                "Selesai. Video tersimpan di Galeri > Movies > VideoResizer ($displayName)."
                            } else {
                                "Selesai, tetapi gagal menyalin ke galeri publik. Video tetap tersedia lewat tombol Share di bawah."
                            }

                            if (thumbnailFile != null) {
                                val extracted = extractVideoThumbnail(result.outputFile, thumbnailFile)
                                if (extracted) {
                                    VideoHistoryStore.add(
                                        context,
                                        VideoHistoryEntry(
                                            id = UUID.randomUUID().toString(),
                                            createdAt = System.currentTimeMillis(),
                                            outputFilePath = result.outputFile.absolutePath,
                                            thumbnailPath = thumbnailFile.absolutePath,
                                            sourceUri = request.sourceUri.toString(),
                                            aspectRatioName = request.aspectRatio.name,
                                            resolutionName = request.resolution.name,
                                            rotationName = request.rotation.name,
                                            muteAudio = request.muteAudio,
                                            trimStartMs = request.trimStartMs,
                                            trimEndMs = request.trimEndMs,
                                            resizeModeName = request.resizeMode.name,
                                            customWidth = request.customWidth,
                                            customHeight = request.customHeight,
                                            qualityName = request.quality.name,
                                            customBitrateKbps = request.customBitrateKbps,
                                            publicUri = publicUri?.toString(),
                                            watermarkUri = request.watermarkUri?.toString(),
                                            watermarkPositionName = request.watermarkPosition.name,
                                            watermarkOpacityPercent = request.watermarkOpacityPercent,
                                            watermarkScalePercent = request.watermarkScalePercent,
                                            captionText = request.captionText,
                                            captionPositionName = request.captionPosition.name,
                                            flipName = request.flip.name,
                                            frameRateName = request.frameRate.name
                                        )
                                    )
                                }
                            }

                            Triple(message, result.outputFile, publicUri)
                        }
                        // Back on Main (scope's default context) — safe to
                        // touch Compose state here.
                        onDone(message, resultFile, galleryUri)
                    }
                }
                is ResizeResult.Failure -> {
                    // UX FIX: raw ExportException messages (codec names,
                    // stack-trace-ish text) mean nothing to a novice user.
                    // Lead with a plain-language sentence and actionable
                    // suggestion, keep the technical detail available but
                    // secondary for anyone who wants to report a bug.
                    onDone(
                        "Gagal memproses video. Coba lagi, atau pilih resolusi/durasi yang lebih kecil. " +
                            "(Detail teknis: ${result.message})",
                        null,
                        null
                    )
                }
            }
        }
    )
}

/**
 * Gallery integration: opens [uri] directly in whatever app the user has
 * set as their default video/gallery viewer (ACTION_VIEW), instead of
 * always routing through the generic Share sheet. Falls back to a plain
 * message if no such app is installed, rather than crashing.
 */
private fun openInGallery(context: android.content.Context, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
        }
        context.startActivity(intent)
    } catch (e: android.content.ActivityNotFoundException) {
        android.util.Log.w(LOG_TAG, "openInGallery", e)
        android.widget.Toast.makeText(context, "Tidak ada aplikasi Galeri yang bisa membuka video ini.", android.widget.Toast.LENGTH_LONG).show()
    } catch (e: SecurityException) {
        android.util.Log.w(LOG_TAG, "openInGallery", e)
        android.widget.Toast.makeText(context, "Tidak bisa membuka video ini di Galeri.", android.widget.Toast.LENGTH_LONG).show()
    }
}

/**
 * Decodes [path] downsampled to roughly [reqHeightPx] tall instead of full
 * resolution (Batch 44 — MICRO_POLISH_GUIDE Prioritas 5). Both call sites
 * that use this (StudioEntryCard's 72dp list thumbnail, ResizerScreen's
 * before/after result preview) only ever display the result at a few
 * hundred px at most, but were decoding the underlying JPEG — which is
 * saved at the FULL output resolution by [extractVideoThumbnail], e.g.
 * ~8MB as an ARGB_8888 Bitmap for a 1080p export — at full size every
 * single time. `inJustDecodeBounds` reads just the header first (no pixel
 * data) to compute a power-of-two `inSampleSize`, so the real decode below
 * never allocates more than it needs to actually show on screen.
 */
private fun decodeSampledBitmapFromFile(path: String, reqHeightPx: Int): Bitmap? {
    return CrashLogger.nonFatal<Bitmap?>(
        onFailure = { e ->
            android.util.Log.e(LOG_TAG, "decodeSampledBitmapFromFile", e)
            null
        }
    ) {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOptions)
        var sampleSize = 1
        val rawHeight = boundsOptions.outHeight
        if (rawHeight > reqHeightPx && reqHeightPx > 0) {
            while (rawHeight / (sampleSize * 2) >= reqHeightPx) sampleSize *= 2
        }
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(path, decodeOptions)
    }
}

/**
 * Batch 92: thumbnail kartu Riwayat. (1) file thumbnail tersimpan; bila hilang (entri lama di `cacheDir` yang sudah disapu, atau GIF
 * yang `thumbnailPath`-nya berkas cache) -> (2) thumbnail MediaStore dari salinan Galeri ([VideoHistoryEntry.publicUri], item milik
 * app sendiri sehingga terbaca tanpa izin tambahan; video & GIF). Null hanya bila keduanya tak ada (mis. dihapus dari Galeri).
 */
private fun loadHistoryThumbnail(context: android.content.Context, entry: VideoHistoryEntry, reqPx: Int): Bitmap? {
    val saved = decodeSampledBitmapFromFile(entry.thumbnailPath, reqPx)
    if (saved != null && !isNearlyBlack(saved)) return saved
    // Batch 154: thumbnail tersimpan hitam (GIF/video berawalan gelap, termasuk entri lama) -> ambil bingkai tengah hasil.
    visibleFrame(context, entry, reqPx)?.let { return it }
    if (saved != null) return saved
    val publicUri = entry.publicUri?.let { Uri.parse(it) } ?: return null
    return CrashLogger.nonFatal<Bitmap?>(
        onFailure = { e ->
            android.util.Log.w(LOG_TAG, "loadHistoryThumbnail", e)
            null
        }
    ) {
        context.contentResolver.loadThumbnail(publicUri, android.util.Size(reqPx, reqPx), null)
    }
}

/**
 * Folder thumbnail Riwayat (`filesDir/thumbs`). Batch 92: dulu `cacheDir/thumbs` -> dibersihkan Android/pembersih HP (mis. Infinix)
 * kapan saja, sehingga kartu Riwayat jatuh ke ikon placeholder. `filesDir` tak disapu pembersih cache. Hasil `mkdirs()` dipakai,
 * bukan diabaikan. Best-effort: gagal hanya dicatat ke logcat dan tidak melempar — [extractVideoThumbnail] lalu gagal sendiri
 * dan mengembalikan `false` (thumbnail dilewati, ekspor tetap jalan).
 */
private fun ensureThumbDir(baseDir: File): File {
    val dir = File(baseDir, "thumbs")
    if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
        android.util.Log.w(LOG_TAG, "ensureThumbDir: gagal membuat ${dir.absolutePath}")
    }
    return dir
}

/** Batch 154: bingkai tidak hitam dari HASIL ekspor (posisi 50%, 25%, 75%); null bila hasil tak terbaca atau memang gelap semua. */
private fun visibleFrame(context: android.content.Context, entry: VideoHistoryEntry, reqPx: Int): Bitmap? =
    CrashLogger.nonFatal<Bitmap?>(
        onFailure = { e ->
            android.util.Log.w(LOG_TAG, "visibleFrame", e)
            null
        }
    ) {
        val file = File(entry.outputFilePath)
        val uri = if (file.exists()) Uri.fromFile(file) else entry.publicUri?.let { Uri.parse(it) }
        when {
            uri == null -> null
            entry.kind == "GIF" -> visibleGifFrame(context, uri, reqPx)
            else -> visibleVideoFrame(context, uri, reqPx)
        }
    }

@Suppress("DEPRECATION") // Movie: satu-satunya API bawaan utk melompat ke bingkai GIF tertentu.
private fun visibleGifFrame(context: android.content.Context, uri: Uri, reqPx: Int): Bitmap? {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val movie = android.graphics.Movie.decodeByteArray(bytes, 0, bytes.size) ?: return null
    if (movie.width() <= 0 || movie.height() <= 0) return null
    val scale = (reqPx.toFloat() / movie.height()).coerceAtMost(1f)
    val width = (movie.width() * scale).toInt().coerceAtLeast(1)
    val height = (movie.height() * scale).toInt().coerceAtLeast(1)
    for (fraction in floatArrayOf(0.5f, 0.25f, 0.75f)) {
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(frame)
        canvas.scale(scale, scale)
        movie.setTime((movie.duration() * fraction).toInt())
        movie.draw(canvas, 0f, 0f)
        if (!isNearlyBlack(frame)) return frame
    }
    return null
}

private fun visibleVideoFrame(context: android.content.Context, uri: Uri, reqPx: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        floatArrayOf(0.5f, 0.25f, 0.75f).asSequence()
            .mapNotNull { fraction ->
                val timeUs = (durationMs * 1000 * fraction).toLong()
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, reqPx, reqPx)
            }
            .firstOrNull { !isNearlyBlack(it) }
    } finally {
        retriever.release()
    }
}

/** Batch 150: true bila bingkai nyaris hitam total (sampel kisi 8x8), mis. pembuka fade-in. */
private fun isNearlyBlack(frame: Bitmap): Boolean = (0 until 64).all { i ->
    val pixel = frame.getPixel((i % 8) * frame.width / 8, (i / 8) * frame.height / 8)
    android.graphics.Color.red(pixel) + android.graphics.Color.green(pixel) + android.graphics.Color.blue(pixel) < 48
}

/** Grabs the first non-black frame (at 0s, 1s, or 3s) of [videoFile] and saves it as a JPEG at [thumbnailFile]. Returns success. */
private fun extractVideoThumbnail(videoFile: File, thumbnailFile: File): Boolean {
    val retriever = MediaMetadataRetriever()
    return try {
        CrashLogger.nonFatal<Boolean>(
            onFailure = { e ->
                android.util.Log.e(LOG_TAG, "extractVideoThumbnail", e)
                false
            }
        ) {
            retriever.setDataSource(videoFile.absolutePath)
            var frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return false
            for (timeUs in longArrayOf(1_000_000L, 3_000_000L)) {
                if (!isNearlyBlack(frame)) break
                val later = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST) ?: break
                frame.recycle()
                frame = later
            }
            java.io.FileOutputStream(thumbnailFile).use { out ->
                frame.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            frame.recycle()
            true
        }
    } finally {
        retriever.release()
    }
}

private fun shareVideo(context: android.content.Context, file: File) {
    if (!file.exists()) {
        android.widget.Toast.makeText(context, "File video tidak ditemukan (mungkin cache sudah dibersihkan).", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    shareVideoUri(context, uri)
}

/**
 * Gallery integration: shares the durable public MediaStore copy directly
 * by its content:// Uri (no FileProvider wrapping needed — it's already a
 * content Uri). Prefer this over [shareVideo] wherever a [VideoHistoryEntry]
 * has [VideoHistoryEntry.publicUri] set, since the private cache file it
 * also tracks can be evicted by Android at any time under storage
 * pressure, while the public Gallery copy sticks around.
 */
private fun shareVideoUri(context: android.content.Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share resized video"))
}

/** GIF counterpart of [shareVideo] — same FileProvider-wrapping approach, just "image/gif" mime. */
private fun shareGifFile(context: android.content.Context, file: File) {
    if (!file.exists()) {
        android.widget.Toast.makeText(context, "File GIF tidak ditemukan (mungkin cache sudah dibersihkan).", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    shareGifUri(context, uri)
}

/**
 * GIF counterpart of [shareVideoUri] — shares the durable public MediaStore
 * copy directly by its content:// Uri. Prefer this over [shareGifFile]
 * wherever a [VideoHistoryEntry] has a non-null publicUri, same reasoning
 * as the video-share helpers above.
 */
private fun shareGifUri(context: android.content.Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/gif"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share GIF"))
}

/** GIF counterpart of [openInGallery] — same ACTION_VIEW approach, just "image/gif" mime. */
private fun openGifInGallery(context: android.content.Context, uri: Uri) {
    try {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "image/gif")
        }
        context.startActivity(intent)
    } catch (e: android.content.ActivityNotFoundException) {
        android.util.Log.w(LOG_TAG, "openGifInGallery", e)
        android.widget.Toast.makeText(context, "Tidak ada aplikasi Galeri yang bisa membuka GIF ini.", android.widget.Toast.LENGTH_LONG).show()
    } catch (e: SecurityException) {
        android.util.Log.w(LOG_TAG, "openGifInGallery", e)
        android.widget.Toast.makeText(context, "Tidak bisa membuka GIF ini di Galeri.", android.widget.Toast.LENGTH_LONG).show()
    }
}

/** Metadata sumber untuk layar GIF: durasi, ukuran mentah (untuk pratinjau) dan ukuran TAMPIL (rotasi diperhitungkan; untuk label Resolusi). */
private data class GifSourceInfo(val durationMs: Long, val width: Int, val height: Int, val displayWidth: Int, val displayHeight: Int)

/** Batch 116: isi dialog "Detail" hasil GIF (meniru panel Detail aplikasi pembanding). */
private data class GifResultDetail(
    val fileName: String,
    val location: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val durationMs: Long,
    val frames: Int
)

/** Batch 118: isi kartu hasil GIF di atas layar (ukuran besar -> spesifikasi -> lokasi -> peringatan opsional), menggantikan satu kalimat panjang. */
private data class GifResultSummary(
    val sizeText: String,
    val specText: String,
    val locationText: String,
    val warning: String?,
    val passLog: String? = null
)

/** Batch 117: baris radio (lingkaran + label) ala panel Simpan aplikasi pembanding; seluruh baris bisa diketuk. */
@Composable
private fun SaveRadioRow(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f)
        )
    }
}

/** Batch 116: mm:ss.SSS (mis. 00:14.826). */
private fun formatGifDuration(ms: Long): String {
    val total = ms.coerceAtLeast(0L)
    return String.format(java.util.Locale.US, "%02d:%02d.%03d", total / 60_000, (total / 1000) % 60, total % 1000)
}

/** Batch 116: FPS >= nilai ini memunculkan dialog "Perhatian" sebelum ekspor (video pembanding: peringatan muncul pada 30 FPS). */
private const val HIGH_FPS_WARNING_THRESHOLD = 25

/** Batch 121: mode "Target ukuran" (bawaan aktif, maks 14 MB desimal): persen Kompres dicari otomatis agar GIF <= target. */
private const val GIF_TARGET_MAX_MB = 14f
private const val GIF_TARGET_MIN_MB = 1f
private const val GIF_BYTES_PER_MB = 1_000_000L

/** Batch 115: lebar slider Resolusi dibulatkan ke kelipatan 10 px; ujung atas = ukuran asli sumber (1:1) persis. */
private fun snapGifWidth(raw: Int, minWidth: Int, maxWidth: Int): Int {
    if (raw >= maxWidth - 4) return maxWidth
    return (((raw + 5) / 10) * 10).coerceIn(minWidth, maxWidth)
}

/**
 * Standalone "Video ke GIF" screen. Deliberately not folded into
 * ResizerScreen: GIF export is a completely different pipeline
 * (GifExporter, no Transformer/Media3 involved) with its own narrower
 * settings (fps/width instead of the full resize option set), so a separate
 * screen keeps both simpler than one screen branching on output format.
 *
 * Reuses VideoPickerCard/VideoEditorPreview/FilmstripExtractor from the
 * main resizer flow for a consistent picking/trimming experience.
 *
 * Batch 57: the "Kompres GIF" second mode this screen briefly gained in
 * Batch 55 (compress an existing GIF file via GifCompressor.kt) has been
 * removed entirely — see PROJECT_STATE.md Batch 57 for why. This screen is
 * back to exactly its original single-purpose "Video ke GIF" flow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GifScreen(
    onBack: () -> Unit,
    prefill: GifPrefill? = null,
    onPrefillConsumed: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var sourceWidth by remember { mutableIntStateOf(0) }
    var sourceHeight by remember { mutableIntStateOf(0) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var filmstrip by remember(selectedUri, durationMs) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var fps by remember { mutableIntStateOf(30) }
    var displayWidth by remember { mutableIntStateOf(0) }
    var displayHeight by remember { mutableIntStateOf(0) }
    var targetWidth by remember { mutableIntStateOf(540) }
    var gifQuality by remember { mutableStateOf(GifQuality.TINGGI) }
    var compressEnabled by remember { mutableStateOf(false) }
    var compressPercent by remember { mutableFloatStateOf(70f) }
    var showHighFpsWarning by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var resultDetail by remember { mutableStateOf<GifResultDetail?>(null) }
    var showResultDetail by remember { mutableStateOf(false) }
    var resultSummary by remember { mutableStateOf<GifResultSummary?>(null) }
    var targetEnabled by remember { mutableStateOf(true) }
    var targetShrink by remember { mutableStateOf(true) }
    var targetMb by remember { mutableFloatStateOf(GIF_TARGET_MAX_MB) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var galleryUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // Shared by the picker launcher below and the prefill effect further
    // down — both need "duration/width/height of this uri, or null if it
    // can't be read", so this factors out the duplicate MediaMetadataRetriever
    // probe rather than having two near-identical copies of it in one screen.
    suspend fun loadSourceMetadata(uri: Uri): GifSourceInfo? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            CrashLogger.nonFatal<GifSourceInfo?>(
                onFailure = { e ->
                    android.util.Log.e(LOG_TAG, "loadSourceMetadata", e)
                    CrashLogger.logCaught(context, "loadSourceMetadata", e)
                    null
                }
            ) {
                retriever.setDataSource(context, uri)
                val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val quarterTurn = rotation == 90 || rotation == 270
                if (d > 0) GifSourceInfo(d, w, h, if (quarterTurn) h else w, if (quarterTurn) w else h) else null
            }
        } finally {
            retriever.release()
        }
    }

    // Batch 13: video Uri now comes from the in-app VideoPickerScreen
    // overlay instead of the OS Photo Picker — see the identical comment on
    // ResizerScreen's handlePickedVideo for why takePersistableUriPermission
    // is still attempted (harmless no-op for a plain MediaStore Uri).
    var showVideoPicker by remember { mutableStateOf(false) }
    fun handlePickedVideo(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        resultFile = null
        resultSummary = null
        galleryUri = null
        message = null
        scope.launch {
            val loaded = loadSourceMetadata(uri)
            if (loaded != null) {
                selectedUri = uri
                durationMs = loaded.durationMs
                sourceWidth = loaded.width
                sourceHeight = loaded.height
                displayWidth = loaded.displayWidth
                displayHeight = loaded.displayHeight
                trimRange = 0f..1f
            } else {
                message = "Video ini tidak bisa dibaca."
            }
        }
    }

    // "Edit ulang" from a saved GIF history entry — see GifPrefill's doc
    // comment. Re-probes duration/width/height rather than trusting a
    // possibly-stale saved value, same caution StudioScreen's onEditAgain
    // already applies before reopening ResizerScreen with a video prefill.
    LaunchedEffect(prefill) {
        val p = prefill ?: return@LaunchedEffect
        val loaded = loadSourceMetadata(p.uri)
        if (loaded != null) {
            val d = loaded.durationMs
            selectedUri = p.uri
            durationMs = d
            sourceWidth = loaded.width
            sourceHeight = loaded.height
            displayWidth = loaded.displayWidth
            displayHeight = loaded.displayHeight
            p.fps?.let { fps = it }
            p.targetWidth?.let { targetWidth = it }
            trimRange = prefillTrimRange(p.trimStartMs, p.trimEndMs, d)
            resultFile = null
            galleryUri = null
            message = null
        } else {
            message = "Video sumber tidak lagi bisa diakses (mungkin sudah dihapus/dipindah)."
        }
        onPrefillConsumed()
    }

    LaunchedEffect(selectedUri, durationMs) {
        val uri = selectedUri
        if (uri != null) {
            FilmstripExtractor.stream(context, uri, durationMs, FILMSTRIP_FRAMES).collect { filmstrip = it }
        }
    }

    val startMs = (trimRange.start * durationMs).toLong()
    val endMs = (trimRange.endInclusive * durationMs).toLong()
    val clipSeconds = (endMs - startMs).coerceAtLeast(0L) / 1000.0
    val estimatedFrames = (clipSeconds * fps).toInt().coerceAtLeast(0)
    // Mirrors GifExporter.MAX_FRAMES: keeps the button's own warning in sync
    // with the backstop the exporter itself enforces, rather than letting
    // the UI promise something the exporter would silently cap anyway.
    val framesTooMany = estimatedFrames > GifExporter.MAX_FRAMES
    // Batch 116 ("1:1 Stretch", meniru aplikasi pembanding: Resolusi "453x453"): keluaran PERSEGI, tinggi = lebar; seluruh frame
    // diregangkan ke persegi itu (tanpa crop/pita). Ujung atas slider = sisi terpanjang sumber (maks MAX_UI_WIDTH).
    val dispWidth = if (displayWidth > 0) displayWidth else sourceWidth
    val dispHeight = if (displayHeight > 0) displayHeight else sourceHeight
    val longestSide = maxOf(dispWidth, dispHeight)
    val maxSliderWidth = if (longestSide > 0) minOf(longestSide, GifExporter.MAX_UI_WIDTH) else GifExporter.MAX_UI_WIDTH
    val minSliderWidth = minOf(GifExporter.MIN_WIDTH, maxSliderWidth)
    val effectiveWidth = targetWidth.coerceIn(minSliderWidth, maxSliderWidth)
    val effectiveHeight = GifExporter.outputHeightFor(effectiveWidth, dispWidth, dispHeight, true)

    // Same reasoning as BatchScreen's BackHandler fix (see its comment):
    // no Navigation-Compose back stack here, screens are manual state, so
    // without this a system back press/gesture falls through to the
    // default platform behavior and exits the whole app instead of
    // returning to the Resizer screen underneath.
    // UX FIX (Batch 43, audit "back/cancel belum merata"): both the
    // system back gesture and the toolbar arrow used to silently cancel
    // activeJob + exit with zero warning while a GIF export was actively
    // running — the on-screen "Batalkan" button (during progress) was the
    // only path that ever asked/confirmed anything. Same gap
    // ResizerScreen/CompressorScreen/BatchScreen already closed for
    // themselves via showExitWhileProcessingConfirm. Only asks when
    // isProcessing; back while idle behaves exactly as before (immediate
    // onBack(), no dialog).
    var showExitWhileProcessingConfirm by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = true) {
        if (isProcessing) showExitWhileProcessingConfirm = true else onBack()
    }
    if (showExitWhileProcessingConfirm) {
        AlertDialog(
            onDismissRequest = { showExitWhileProcessingConfirm = false },
            title = { Text("Batalkan proses?") },
            text = { Text("Proses GIF sedang berjalan. Keluar sekarang akan menghentikan dan membatalkan proses ini.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showExitWhileProcessingConfirm = false
                    activeJob?.cancel()
                    isProcessing = false
                    onBack()
                }) { Text("Batalkan proses", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showExitWhileProcessingConfirm = false }) { Text("Tetap di sini") }
            }
        )
    }

    // Batch 13: same Box-wrap-Scaffold overlay pattern as ResizerScreen, so
    // VideoPickerScreen can render on top without unmounting this screen.
    // Batch 102: state gulir diangkat supaya seretan di header ikut menggulir halaman.
    val gifScrollState = rememberScrollState()
    // Batch 118: kartu hasil ada di ATAS (hierarki: hasil -> pratinjau -> pengaturan); gulir ke atas otomatis saat hasil baru muncul.
    LaunchedEffect(resultSummary) {
        if (resultSummary != null) gifScrollState.animateScrollTo(0)
    }
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        topBar = {
            ToolTopBar(
                title = "Video ke GIF",
                onBack = { if (isProcessing) showExitWhileProcessingConfirm = true else onBack() },
                scrollState = gifScrollState,
                // Batch 117 (meniru pembanding): centang di kanan atas = lanjut ke Simpan (FPS tinggi -> dialog Perhatian dulu).
                // Batch 118: INI SATU-SATUNYA tombol konfirmasi (tombol "Simpan GIF" kembar di bawah dihapus); redup bila belum bisa
                // disimpan; haptic kuat (LongPress) karena ini aksi konfirmasi.
                actions = {
                    if (selectedUri != null && durationMs > 0 && !isProcessing) {
                        val canSave = endMs > startMs && estimatedFrames > 0 && !framesTooMany
                        DepthIconButton(
                            onClick = {
                                if (canSave) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (fps >= HIGH_FPS_WARNING_THRESHOLD) showHighFpsWarning = true else showSaveSheet = true
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            size = 42.dp,
                            modifier = Modifier.padding(end = 8.dp).alpha(if (canSave) 1f else 0.4f)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = "Simpan GIF")
                        }
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(gifScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedUri == null || durationMs <= 0) {
                VideoPickerCard(
                    onPickClick = { showVideoPicker = true }
                )
            } else {
                // Local val capture instead of !!, same reasoning as
                // ResizerScreen's identical comment above: selectedUri is
                // Compose mutable state (custom getter), so Kotlin can't
                // smart-cast it from the null-check in the `if` above.
                val currentUri = selectedUri
                if (currentUri != null) {
                // Batch 118: hasil di paling atas; ukuran file = angka terbesar, aksi (Bagikan utama) tepat di bawahnya.
                val summary = resultSummary
                val savedGifFile = resultFile
                if (summary != null && savedGifFile != null) {
                    DepthCard(shape = MaterialTheme.shapes.large) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("GIF selesai", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            Text(summary.sizeText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(summary.specText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(summary.locationText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            summary.passLog?.let { log ->
                                Text("Percobaan: $log", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            summary.warning?.let { warn ->
                                Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.height(6.dp))
                            ExportResultActions(
                                outputFile = savedGifFile,
                                onShare = { shareGifFile(context, savedGifFile) },
                                onDeleted = {
                                    resultFile = null
                                    galleryUri = null
                                    resultSummary = null
                                }
                            ) {
                                if (resultDetail != null) {
                                    ReliefOutlinedButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showResultDetail = true }) { Text("Detail", maxLines = 1, softWrap = false) }
                                }
                            }
                        }
                    }
                }
                VideoEditorPreview(
                    uri = currentUri,
                    sourceWidth = sourceWidth,
                    sourceHeight = sourceHeight,
                    durationMs = durationMs,
                    filmstrip = filmstrip,
                    trimRange = trimRange,
                    isForeground = true,
                    onTrimRangeChange = { trimRange = it },
                    onPickDifferent = {
                        showVideoPicker = true
                    },
                    // Batch 117 (meniru pembanding): satu baris chip "30 FPS ... 5 FPS" TEPAT di bawah pratinjau, bisa digeser.
                    belowPreview = {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(30, 25, 20, 15, 10, 5).forEach { f ->
                                DepthChip(
                                    selected = fps == f,
                                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); fps = f },
                                    label = { Text("$f FPS") }
                                )
                            }
                        }
                    }
                )

                // Batch 118: dua tingkat yang jelas (angka utama + satu petunjuk), bukan satu paragraf padat; peringatan terpisah (merah).
                if (framesTooMany) {
                    Text(
                        "~$estimatedFrames frame: terlalu banyak untuk FPS ini. Persingkat rentang trim atau turunkan FPS.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "~$estimatedFrames frame \u2022 ${String.format(java.util.Locale.US, "%.1f", clipSeconds)} dtk",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Ketuk \u2713 di kanan atas untuk memilih resolusi, kualitas, dan Kompres.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isProcessing) {
                    // Batch 117 (meniru pembanding): dialog "Memproses..." = bar, persen di kiri, "Batal" di kanan.
                    Dialog(
                        onDismissRequest = { showExitWhileProcessingConfirm = true },
                        properties = DialogProperties(dismissOnClickOutside = false)
                    ) {
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Memproses...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                DepthProgressBar(
                                    progress = { progress / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("$progress%", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                    ReliefTextButton(onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeJob?.cancel()
                                        isProcessing = false
                                        message = "Dibatalkan."
                                    }) { Text("Batal") }
                                }
                            }
                        }
                    }
                } else {
                    val startExport: () -> Unit = startExport@{
                            val uri = selectedUri ?: return@startExport
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isProcessing = true
                            progress = 0
                            message = null
                            resultFile = null
                            galleryUri = null
                            resultDetail = null
                            resultSummary = null
                            showResultDetail = false
                            val outFile = File(context.cacheDir, "gif_${UUID.randomUUID()}.gif")
                            activeJob = scope.launch {
                                val result = withContext(Dispatchers.Default) {
                                    GifExporter.export(
                                        context = context,
                                        sourceUri = uri,
                                        startMs = startMs,
                                        endMs = endMs,
                                        fps = fps,
                                        targetWidth = effectiveWidth,
                                        quality = gifQuality,
                                        compressPercent = if (!targetEnabled && compressEnabled) compressPercent.roundToInt() else null,
                                        targetBytes = if (targetEnabled) targetMb.roundToInt() * GIF_BYTES_PER_MB else null,
                                        shrinkToTarget = targetEnabled && targetShrink,
                                        squareStretch = true,
                                        outputFile = outFile,
                                        // Batal sungguhan: Job dibatalkan -> mesin berhenti di antara frame & menghapus berkas parsial.
                                        isCancelled = { !isActive },
                                        onProgress = { p ->
                                            // GifExporter.export runs entirely on
                                            // Dispatchers.Default and calls this
                                            // synchronously from that background
                                            // thread — hop back to Main before
                                            // touching Compose state, rather than
                                            // relying on the snapshot system to
                                            // paper over a cross-thread write.
                                            scope.launch(Dispatchers.Main) { progress = p }
                                        }
                                    )
                                }
                                isProcessing = false
                                when (result) {
                                    is GifExportResult.Success -> {
                                        val publicUri = withContext(Dispatchers.IO) {
                                            PublicMovieExporter.publishImage(context, outFile, outFile.name)
                                        }
                                        // Studio history entry (Batch 12).
                                        // thumbnailPath deliberately points
                                        // at the GIF file itself rather than
                                        // a separately-extracted static
                                        // frame: BitmapFactory.decodeFile
                                        // (what StudioEntryCard already
                                        // uses for the thumbnail) happily
                                        // reads a GIF's first frame as a
                                        // plain Bitmap, so no extra
                                        // thumbnail-generation step is
                                        // needed the way the video path
                                        // needs extractVideoThumbnail.
                                        withContext(Dispatchers.IO) {
                                            VideoHistoryStore.add(
                                                context,
                                                VideoHistoryEntry(
                                                    id = UUID.randomUUID().toString(),
                                                    createdAt = System.currentTimeMillis(),
                                                    outputFilePath = outFile.absolutePath,
                                                    thumbnailPath = outFile.absolutePath,
                                                    sourceUri = uri.toString(),
                                                    aspectRatioName = AspectRatioOption.ORIGINAL.name,
                                                    resolutionName = ResolutionOption.ORIGINAL.name,
                                                    rotationName = RotationOption.NONE.name,
                                                    muteAudio = false,
                                                    trimStartMs = startMs,
                                                    trimEndMs = endMs,
                                                    publicUri = publicUri?.toString(),
                                                    kind = "GIF",
                                                    gifFps = fps,
                                                    gifWidthPx = effectiveWidth
                                                )
                                            )
                                        }
                                        resultFile = outFile
                                        galleryUri = publicUri
                                        resultDetail = GifResultDetail(
                                            fileName = outFile.name,
                                            location = if (publicUri != null) "Pictures/VideoResizer/" else "Cache aplikasi (tanpa salinan di Galeri)",
                                            width = result.width,
                                            height = result.height,
                                            sizeBytes = result.sizeBytes,
                                            durationMs = endMs - startMs,
                                            frames = result.frameCount
                                        )
                                        val sizeMb = String.format(java.util.Locale.US, "%.1f", result.sizeBytes / 1_000_000.0)
                                        // Batch 117: ukuran > 13 MB = peringatan biasa; kualitas/resolusi tak pernah diturunkan otomatis.
                                        // Batch 118: hasil tampil sebagai kartu terstruktur di atas layar (bukan satu kalimat panjang).
                                        val usedPercent = result.compressPercentUsed
                                        val compressNote = when {
                                            targetEnabled && result.width < effectiveWidth && usedPercent != null ->
                                                " \u2022 Kompres otomatis $usedPercent% \u2022 Resolusi diturunkan dari $effectiveWidth"
                                            targetEnabled && usedPercent != null && usedPercent >= 100 -> " \u2022 Tanpa kompres"
                                            targetEnabled && usedPercent != null -> " \u2022 Kompres otomatis $usedPercent%"
                                            compressEnabled -> " \u2022 Kompres ${compressPercent.roundToInt()}%"
                                            else -> ""
                                        }
                                        resultSummary = GifResultSummary(
                                            sizeText = "$sizeMb MB",
                                            specText = "${result.width}\u00D7${result.height} \u2022 ${gifQuality.label}$compressNote \u2022 ${result.frameCount} frame",
                                            locationText = if (publicUri != null) {
                                                "Tersimpan di Galeri \u203A Pictures \u203A VideoResizer"
                                            } else {
                                                "Gagal disalin ke galeri publik; tetap tersedia lewat Bagikan."
                                            },
                                            warning = when {
                                                targetEnabled && result.targetReached == false ->
                                                    if (targetShrink) {
                                                        "Target ${targetMb.roundToInt()} MB tidak tercapai walau kompres dan resolusi sudah minimum. Turunkan FPS atau persingkat klip."
                                                    } else {
                                                        "Target ${targetMb.roundToInt()} MB tidak tercapai walau kompres maksimum. Aktifkan \"Kecilkan resolusi bila perlu\", turunkan FPS, atau persingkat klip."
                                                    }
                                                !targetEnabled && result.exceedsSizeWarning ->
                                                    "Melebihi 13 MB. Resolusi dan kualitas tidak diturunkan otomatis; turunkan resolusi/FPS atau perkecil persen Kompres."
                                                else -> null
                                            },
                                            passLog = if (targetEnabled) result.passLog else null
                                        )
                                        message = null
                                    }
                                    is GifExportResult.Failure -> {
                                        message = "Gagal membuat GIF: ${result.reason}"
                                    }
                                }
                            }
                    }
                    // Batch 118: tombol "Simpan GIF" kembar di sini DIHAPUS; konfirmasi hanya lewat centang kanan atas (ToolTopBar.actions).
                    if (showHighFpsWarning) {
                        AlertDialog(
                            onDismissRequest = { showHighFpsWarning = false },
                            title = { Text("Perhatian") },
                            text = { Text("FPS tinggi menghasilkan GIF yang berat") },
                            confirmButton = {
                                ReliefTextButton(onClick = { showHighFpsWarning = false; showSaveSheet = true }) { Text("Ok") }
                            },
                            dismissButton = {
                                ReliefTextButton(onClick = { showHighFpsWarning = false }) { Text("Batal") }
                            }
                        )
                    }
                    if (showSaveSheet) {
                        // Batch 117 (meniru pembanding): panel Simpan dari bawah = Simpan(GIF/MP4) -> Resolusi NxN -> Kualitas (radio
                        // bertumpuk) -> Kompres (+ catatan) -> Batal | Oke. MP4 dimatikan (belum ada).
                        ModalBottomSheet(
                            onDismissRequest = { showSaveSheet = false },
                            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Simpan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    SaveRadioRow("GIF", selected = true, enabled = true, modifier = Modifier.weight(1f), onClick = {})
                                    SaveRadioRow("MP4", selected = false, enabled = false, modifier = Modifier.weight(1f), onClick = {})
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Resolusi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${effectiveWidth}x$effectiveHeight", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                DepthSlider(
                                    value = effectiveWidth.toFloat(),
                                    onValueChange = { raw -> targetWidth = snapGifWidth(raw.roundToInt(), minSliderWidth, maxSliderWidth) },
                                    valueRange = minSliderWidth.toFloat()..maxSliderWidth.toFloat(),
                                    enabled = maxSliderWidth > minSliderWidth
                                )
                                Text(
                                    "Persegi 1:1: seluruh frame diregangkan ke resolusi ini. Ujung kanan = sisi terpanjang video.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text("Kualitas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                listOf(GifQuality.TINGGI, GifQuality.STANDAR, GifQuality.RENDAH).forEach { q ->
                                    SaveRadioRow(
                                        q.label,
                                        selected = gifQuality == q,
                                        enabled = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); gifQuality = q }
                                    )
                                }
                                // Batch 121: "Target ukuran" (bawaan aktif, maks 14 MB): persen Kompres dicari sendiri sampai GIF <= target.
                                // Kompres manual (centang + slider) hanya muncul bila Target ukuran dimatikan.
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .toggleable(
                                            value = targetEnabled,
                                            role = Role.Checkbox,
                                            onValueChange = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); targetEnabled = it }
                                        )
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = targetEnabled, onCheckedChange = null)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Target ukuran", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                if (targetEnabled) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Ukuran maksimum", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${targetMb.roundToInt()} MB", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    DepthSlider(
                                        value = targetMb,
                                        onValueChange = { targetMb = it },
                                        valueRange = GIF_TARGET_MIN_MB..GIF_TARGET_MAX_MB,
                                        enabled = true
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .toggleable(
                                                value = targetShrink,
                                                role = Role.Checkbox,
                                                onValueChange = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); targetShrink = it }
                                            )
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = targetShrink, onCheckedChange = null)
                                        Spacer(Modifier.width(10.dp))
                                        Text("Kecilkan resolusi bila perlu", color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    Text(
                                        if (targetShrink) {
                                            "Kompres dicari otomatis sampai ukuran \u2264 target. Bila kompres wajar belum cukup, resolusi dikecilkan (maks 40%) dan dicatat di hasil. FPS tidak berubah. Ekspor bisa 2\u20135\u00D7 lebih lama."
                                        } else {
                                            "Kompres dicari otomatis sampai ukuran \u2264 target (resolusi dan FPS tidak berubah). Bila target tak tercapai ada peringatan. Ekspor bisa 2\u20135\u00D7 lebih lama."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!targetEnabled) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .toggleable(
                                            value = compressEnabled,
                                            role = Role.Checkbox,
                                            onValueChange = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); compressEnabled = it }
                                        )
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = compressEnabled, onCheckedChange = null)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Kompres", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                // Batch 118: catatan + slider hanya muncul saat Kompres aktif (dulu catatan oranye tampil walau Kompres mati);
                                // label slider dibedakan dari grup radio "Kualitas" di atasnya; arah slider dijelaskan (kiri = file lebih kecil).
                                if (compressEnabled) {
                                    Text(
                                        "Ukuran file GIF dan kualitas berkurang",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Kualitas kompres", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${compressPercent.roundToInt()}%", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    DepthSlider(
                                        value = compressPercent,
                                        onValueChange = { compressPercent = it },
                                        valueRange = GifQualityProfile.MIN_COMPRESS_PERCENT.toFloat()..GifQualityProfile.MAX_COMPRESS_PERCENT.toFloat(),
                                        enabled = true
                                    )
                                    Text(
                                        "Geser ke kiri = berkas makin kecil, gambar makin kasar. Resolusi dan FPS tidak berubah.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ReliefOutlinedButton(
                                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showSaveSheet = false },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Batal", fontWeight = FontWeight.Bold) }
                                    // Batch 118: "Oke" = aksi utama (terisi), "Batal" tetap outline: hierarki tombol jelas.
                                    ReliefButton(
                                        onClick = { showSaveSheet = false; startExport() },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Oke", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }

                message?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                }
                }
            }
        }
    }
    val detail = resultDetail
    if (showResultDetail && detail != null) {
        AlertDialog(
            onDismissRequest = { showResultDetail = false },
            title = { Text("Detail") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nama file: ${detail.fileName}")
                    Text("File Path: ${detail.location}")
                    Text("Lebar: ${detail.width}")
                    Text("Tinggi: ${detail.height}")
                    Text("Ukuran: ${String.format(java.util.Locale.US, "%.1f", detail.sizeBytes / 1_000_000.0)} MB")
                    Text("Durasi: ${formatGifDuration(detail.durationMs)}")
                    Text("Jumlah bingkai: ${detail.frames}")
                }
            },
            confirmButton = { ReliefTextButton(onClick = { showResultDetail = false }) { Text("Tutup") } }
        )
    }
    if (showVideoPicker) {
        VideoPickerScreen(
            onVideoSelected = { uri ->
                showVideoPicker = false
                handlePickedVideo(uri)
            },
            onCancel = { showVideoPicker = false }
        )
    }
    }
}

/** Metadata probed for the picked source video: duration/dimensions (same as every other screen) plus its file size in bytes, real fps, and audio-track presence/bitrate (Batch 33), needed only here to estimate/cap the compressed output size. */
private data class CompressSourceInfo(val durationMs: Long, val width: Int, val height: Int, val sizeBytes: Long, val fps: Int, val hasAudio: Boolean, val audioBitrateBps: Int)

/**
 * Compressor tab: re-encodes a whole video (optionally trimmed) as H.265 at
 * a much lower bitrate than the source needed for the same visual quality,
 * shrinking the file with no visible quality loss for normal viewing — see
 * [CompressionLevel]'s doc comment in VideoResizer.kt for the honest
 * framing ("visually transparent", not literally lossless — no re-encode
 * of an already-lossy video can be). Deliberately its own screen rather
 * than folded into ResizerScreen's quality slider: this is a one-tap
 * "just make it smaller" tool with no aspect/resolution/watermark/caption
 * knobs to configure, closer in spirit to GifScreen than to ResizerScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompressorScreen(
    onBack: () -> Unit,
    prefill: CompressPrefill? = null,
    onPrefillConsumed: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var sourceWidth by remember { mutableIntStateOf(0) }
    var sourceHeight by remember { mutableIntStateOf(0) }
    var sourceSizeBytes by remember { mutableLongStateOf(0L) }
    var sourceFps by remember { mutableIntStateOf(0) }
    var sourceHasAudio by remember { mutableStateOf(true) }
    var sourceAudioBitrateBps by remember { mutableIntStateOf(0) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var filmstrip by remember(selectedUri, durationMs) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var level by remember { mutableStateOf(CompressionLevel.RECOMMENDED) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultSizeBytes by remember { mutableLongStateOf(0L) }
    var galleryUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    // BUG FIX (Batch 31): sebelumnya screen ini hanya menyimpan coroutine
    // Job pembungkus (yang langsung selesai begitu compress() memulai
    // pipeline async-nya, sebelum sempat menunggu apa pun) — jadi tombol
    // "Batalkan" & back-saat-proses TIDAK pernah benar-benar menghentikan
    // Transformer. Encoder tetap jalan diam-diam di background (buang
    // baterai/CPU) dan callback onDone masih bisa nyelonong menulis hasil
    // ke galeri/history setelah UI sudah "dibatalkan". Sama seperti
    // activeTransformer di ResizerScreen (baris ~634) & BatchScreen (baris
    // ~1821) — cancel yang benar adalah Transformer.cancel(), bukan Job.
    var activeTransformer by remember { mutableStateOf<androidx.media3.transformer.Transformer?>(null) }
    var showVideoPicker by remember { mutableStateOf(false) }

    // Same duration/width/height probe every other screen uses, plus the
    // source file's own size (via its AssetFileDescriptor length) and real
    // fps (Batch 32 — via MediaExtractor's video track MediaFormat, since
    // MediaMetadataRetriever has no reliable "playback fps" key; its
    // CAPTURE_FRAMERATE key is for slow-mo capture rate, not this), which
    // only this screen needs, to estimate/cap the compressed output size.
    suspend fun loadSourceInfo(uri: Uri): CompressSourceInfo? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            CrashLogger.nonFatal<CompressSourceInfo?>(
                onFailure = { e ->
                    android.util.Log.e(LOG_TAG, "loadSourceInfo", e)
                    CrashLogger.logCaught(context, "loadSourceInfo", e)
                    null
                }
            ) {
                retriever.setDataSource(context, uri)
                val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val size = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                }.getOrNull() ?: -1L
                // 0 = "couldn't probe" — computeCompressTargetBitrateBps /
                // estimateCompressedSizeBytes both fall back to ASSUMED_FPS.
                // Same MediaExtractor pass also checks for an audio track
                // (Batch 33) — hasAudio defaults to true (old assumed-present
                // behavior) only if the probe itself fails; a probe that
                // succeeds but finds zero audio tracks correctly reports false.
                var fps = 0
                var hasAudio = true
                var audioBitrateBps = 0
                val probed = runCatching {
                    val extractor = android.media.MediaExtractor()
                    try {
                        extractor.setDataSource(context, uri, null)
                        var foundAudio = false
                        for (i in 0 until extractor.trackCount) {
                            val format = extractor.getTrackFormat(i)
                            val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: continue
                            if (mime.startsWith("video/") && format.containsKey(android.media.MediaFormat.KEY_FRAME_RATE)) {
                                fps = format.getInteger(android.media.MediaFormat.KEY_FRAME_RATE)
                            } else if (mime.startsWith("audio/")) {
                                foundAudio = true
                                if (format.containsKey(android.media.MediaFormat.KEY_BIT_RATE)) {
                                    audioBitrateBps = format.getInteger(android.media.MediaFormat.KEY_BIT_RATE)
                                }
                            }
                        }
                        foundAudio
                    } finally {
                        extractor.release()
                    }
                }
                probed.onSuccess { hasAudio = it }
                if (d > 0 && size > 0) CompressSourceInfo(d, w, h, size, fps, hasAudio, audioBitrateBps) else null
            }
        } finally {
            retriever.release()
        }
    }

    fun handlePickedVideo(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        resultFile = null
        galleryUri = null
        message = null
        scope.launch {
            val info = loadSourceInfo(uri)
            if (info != null) {
                selectedUri = uri
                durationMs = info.durationMs
                sourceWidth = info.width
                sourceHeight = info.height
                sourceSizeBytes = info.sizeBytes
                sourceFps = info.fps
                sourceHasAudio = info.hasAudio
                sourceAudioBitrateBps = info.audioBitrateBps
                trimRange = 0f..1f
            } else {
                message = "Video ini tidak bisa dibaca."
            }
        }
    }

    // Batch 131: "Edit ulang" Riwayat -> sumber (hasil atau video asli) + potongan terisi; probe ulang (bukan percaya nilai tersimpan), sekali pakai.
    LaunchedEffect(prefill) {
        val p = prefill ?: return@LaunchedEffect
        val info = loadSourceInfo(p.uri)
        if (info != null) {
            selectedUri = p.uri
            durationMs = info.durationMs
            sourceWidth = info.width
            sourceHeight = info.height
            sourceSizeBytes = info.sizeBytes
            sourceFps = info.fps
            sourceHasAudio = info.hasAudio
            sourceAudioBitrateBps = info.audioBitrateBps
            trimRange = prefillTrimRange(p.trimStartMs, p.trimEndMs, info.durationMs)
            resultFile = null
            galleryUri = null
            message = null
        } else {
            message = "Video tidak lagi bisa diakses (mungkin sudah dihapus/dipindah)."
        }
        onPrefillConsumed()
    }

    LaunchedEffect(selectedUri, durationMs) {
        val uri = selectedUri
        if (uri != null) {
            FilmstripExtractor.stream(context, uri, durationMs, FILMSTRIP_FRAMES).collect { filmstrip = it }
        }
    }

    val startMs = (trimRange.start * durationMs).toLong()
    val endMs = (trimRange.endInclusive * durationMs).toLong()
    val clipDurationMs = (endMs - startMs).coerceAtLeast(0L)
    val estimatedNewSizeBytes = if (selectedUri != null && clipDurationMs > 0) {
        VideoResizer.estimateCompressedSizeBytes(
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            sourceDurationMs = durationMs,
            sourceFileSizeBytes = sourceSizeBytes,
            clipDurationMs = clipDurationMs,
            muteAudio = false,
            level = level,
            sourceFps = sourceFps,
            sourceHasAudio = sourceHasAudio,
            sourceAudioBitrateBps = sourceAudioBitrateBps
        )
    } else null
    // Same reasoning as source size: proportional slice of the whole
    // file's bytes for the trimmed range, so the "before" side of the
    // before/after comparison reflects the clip being exported, not the
    // whole source file, when a trim is applied.
    val originalClipSizeBytes = if (durationMs > 0 && sourceSizeBytes > 0) {
        (sourceSizeBytes * (clipDurationMs.toDouble() / durationMs.toDouble())).toLong()
    } else 0L

    // Batch 34: factored out so the "Batalkan" button (during progress),
    // the confirm dialog's own button, and nothing else duplicate this —
    // exact same real-cancel logic Batch 31 fixed (Transformer.cancel() +
    // ExportForegroundService.stop(), not just resetting UI state).
    fun cancelCompress() {
        activeTransformer?.cancel()
        activeTransformer = null
        ExportForegroundService.stop(context)
        isProcessing = false
        message = "Dibatalkan."
    }

    // UX FIX (Batch 34, Pending Queue item): previously back (both the
    // toolbar arrow and the system gesture/button) silently cancelled and
    // exited mid-export with zero warning — same gap ResizerScreen already
    // closed for itself via showExitWhileProcessingConfirm (baris ~648).
    // Only asks when isProcessing; back when idle behaves exactly as
    // before (immediate onBack(), no dialog).
    var showExitWhileProcessingConfirm by remember { mutableStateOf(false) }

    // Same BackHandler reasoning as every other manual-state screen here.
    androidx.activity.compose.BackHandler(enabled = true) {
        if (isProcessing) showExitWhileProcessingConfirm = true else onBack()
    }
    if (showExitWhileProcessingConfirm) {
        AlertDialog(
            onDismissRequest = { showExitWhileProcessingConfirm = false },
            title = { Text("Batalkan proses?") },
            text = { Text("Video sedang dikompres. Keluar sekarang akan menghentikan dan membatalkan proses ini.") },
            confirmButton = {
                ReliefTextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showExitWhileProcessingConfirm = false
                    cancelCompress()
                    onBack()
                }) { Text("Batalkan proses", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                ReliefTextButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showExitWhileProcessingConfirm = false }) { Text("Tetap di sini") }
            }
        )
    }

    // Batch 102: state gulir diangkat supaya seretan di header ikut menggulir halaman.
    val compressorScrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        topBar = {
            ToolTopBar(
                title = "Kompres Video",
                onBack = { if (isProcessing) showExitWhileProcessingConfirm = true else onBack() },
                scrollState = compressorScrollState
            )
        },
        // Batch 151: aksi utama di DOK TETAP (pola sama dgn Resizer): tombol/progres selalu terlihat tanpa menggulir.
        bottomBar = {
            if (selectedUri != null && durationMs > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollable(compressorScrollState, Orientation.Vertical, reverseDirection = true)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .depthRaised(LocalDepthSpec.current, RoundedCornerShape(26.dp), DepthSize.MEDIUM)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                        if (isProcessing) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DepthProgressBar(
                                    progress = { progress / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                // Batch 132: pola sama dgn dok Resizer (teks berbobot 1, label tombol tak membungkus).
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Mengompres… $progress%",
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 2,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReliefOutlinedButton(onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        cancelCompress()
                                    }) { Text("Batalkan", maxLines = 1, softWrap = false) }
                                }
                            }
                        } else {
                            ReliefButton(
                                onClick = {
                                    val uri = selectedUri ?: return@ReliefButton
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isProcessing = true
                                    progress = 0
                                    message = null
                                    resultFile = null
                                    galleryUri = null
                                    val id = UUID.randomUUID().toString()
                                    val outFile = File(context.cacheDir, "compressed_$id.mp4")
                                    val request = CompressRequest(
                                        sourceUri = uri,
                                        outputFile = outFile,
                                        sourceWidth = sourceWidth,
                                        sourceHeight = sourceHeight,
                                        sourceDurationMs = durationMs,
                                        sourceFileSizeBytes = sourceSizeBytes,
                                        sourceFps = sourceFps,
                                        sourceHasAudio = sourceHasAudio,
                                        sourceAudioBitrateBps = sourceAudioBitrateBps,
                                        trimStartMs = startMs,
                                        trimEndMs = endMs,
                                        level = level
                                    )
                                    // BUG FIX (Batch 31): jalankan lewat foreground
                                    // service yang sama dengan ResizerScreen/BatchScreen
                                    // agar proses kompres video besar tidak dibunuh OS
                                    // saat app di-background, dan progresnya terlihat
                                    // di notifikasi — screen ini sebelumnya tidak
                                    // memakainya sama sekali.
                                    ExportForegroundService.start(context)
                                    activeTransformer = VideoResizer(context).compress(
                                        request,
                                        onProgress = { p ->
                                            progress = p
                                            ExportForegroundService.updateProgress(context, p)
                                        },
                                        onDone = { result ->
                                            isProcessing = false
                                            activeTransformer = null
                                            ExportForegroundService.stop(context)
                                            when (result) {
                                                    is ResizeResult.Success -> {
                                                        scope.launch {
                                                            val (msg, pubUri, outSize) = withContext(Dispatchers.IO) {
                                                                val displayName = result.outputFile.name
                                                            val publicUri = PublicMovieExporter.publish(context, result.outputFile, displayName)
                                                                val size = result.outputFile.length()
                                                                val thumbDir = ensureThumbDir(context.filesDir)
                                                                val thumbnailFile = File(thumbDir, "thumb_$id.jpg")
                                                                if (extractVideoThumbnail(result.outputFile, thumbnailFile)) {
                                                                    VideoHistoryStore.add(
                                                                        context,
                                                                        VideoHistoryEntry(
                                                                            id = id,
                                                                            createdAt = System.currentTimeMillis(),
                                                                            outputFilePath = result.outputFile.absolutePath,
                                                                            thumbnailPath = thumbnailFile.absolutePath,
                                                                            sourceUri = uri.toString(),
                                                                            aspectRatioName = AspectRatioOption.ORIGINAL.name,
                                                                            resolutionName = ResolutionOption.ORIGINAL.name,
                                                                            rotationName = RotationOption.NONE.name,
                                                                            muteAudio = false,
                                                                            trimStartMs = startMs,
                                                                            trimEndMs = endMs,
                                                                            publicUri = publicUri?.toString(),
                                                                            kind = "COMPRESS"
                                                                        )
                                                                    )
                                                                }
                                                                val savedPercent = if (originalClipSizeBytes > 0) {
                                                                ((1.0 - size.toDouble() / originalClipSizeBytes.toDouble()) * 100.0).coerceIn(0.0, 99.0).roundToInt()
                                                                } else 0
                                                                val doneMessage = if (publicUri != null) {
                                                                "Selesai. Tersimpan di Galeri > Movies > VideoResizer. Ukuran turun $savedPercent%, menjadi ${formatFileSize(size)}."
                                                                } else {
                                                                "Selesai (${formatFileSize(size)}, turun $savedPercent%), tapi gagal disalin ke galeri publik. Tetap tersedia lewat tombol Share di bawah."
                                                                }
                                                                Triple(doneMessage, publicUri, size)
                                                            }
                                                            resultFile = result.outputFile
                                                            resultSizeBytes = outSize
                                                            galleryUri = pubUri
                                                            message = msg
                                                        }
                                                    }
                                                    is ResizeResult.Failure -> {
                                                        message = "Gagal mengompres video. (Detail teknis: ${result.message})"
                                                    }
                                                }
                                            }
                                        )
                                },
                                enabled = clipDurationMs > 0,
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                            ) {
                                Text("Kompres Video")
                            }
                        }
                }
            }
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(compressorScrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedUri == null || durationMs <= 0) {
                VideoPickerCard(
                    onPickClick = { showVideoPicker = true }
                )
            } else {
                val currentUri = selectedUri
                if (currentUri != null) {
                VideoEditorPreview(
                    uri = currentUri,
                    sourceWidth = sourceWidth,
                    sourceHeight = sourceHeight,
                    durationMs = durationMs,
                    filmstrip = filmstrip,
                    trimRange = trimRange,
                    isForeground = true,
                    onTrimRangeChange = { trimRange = it },
                    onPickDifferent = { showVideoPicker = true }
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionRule("TINGKAT KOMPRESI")
                    DepthChipFlow(spacing = 10.dp) {
                        CompressionLevel.ENTRIES.forEach { opt ->
                            DepthChip(
                                selected = level == opt,
                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); level = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    Text(
                        level.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (estimatedNewSizeBytes != null && originalClipSizeBytes > 0) {
                    val savedPercent = ((1.0 - estimatedNewSizeBytes.toDouble() / originalClipSizeBytes.toDouble()) * 100.0)
                        .coerceIn(0.0, 99.0)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ukuran asli", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatFileSize(originalClipSizeBytes), color = MaterialTheme.colorScheme.onBackground)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Perkiraan hasil", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("~${formatFileSize(estimatedNewSizeBytes)}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                        }
                        Text(
                            "Hemat sekitar ${savedPercent.roundToInt()}% — encode H.265, resolusi & kualitas tampilan tetap sama. Ini perkiraan kasar; ukuran akhir bergantung encoder HP dan bisa jauh berbeda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                message?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                }

                resultFile?.let { savedFile ->
                    ExportResultActions(
                        outputFile = savedFile,
                        onShare = { shareVideo(context, savedFile) },
                        onDeleted = {
                            resultFile = null
                            galleryUri = null
                            message = "Hasil dihapus."
                        }
                    )
                }
                }
            }
        }
    }
    if (showVideoPicker) {
        VideoPickerScreen(
            onVideoSelected = { uri ->
                showVideoPicker = false
                handlePickedVideo(uri)
            },
            onCancel = { showVideoPicker = false }
        )
    }
    }
}
