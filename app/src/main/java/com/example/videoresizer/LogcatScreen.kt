package com.example.videoresizer

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.videoresizer.ui.theme.DepthIconButton
import com.example.videoresizer.ui.theme.rememberThemeBackdrop
import com.example.videoresizer.ui.theme.themeBackdrop
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Batch 107: tab "Logcat Aplikasi" TANPA tampilan log langsung (log sentuhan milik app sendiri membuat daftar live terseret ke bawah
 * terus). Layar hanya memuat status izin Shizuku, aksi pengumpulan log (sekali tekan = satu berkas), dan riwayat berkas.
 *
 * Batch 108 (hierarki tampilan): satu jalur baca atas -> bawah: (1) status Shizuku = SATU baris ringkas berwarna (bukan kartu besar;
 * aksi hanya muncul bila perlu), (2) "Kumpulkan log": satu tombol utama + umpan balik tepat di bawahnya + panel "Dump lanjutan" berisi
 * baris ber-ikon (tampil nonaktif + keterangan bila Shizuku belum diizinkan, tak lagi disembunyikan), (3) "Riwayat": judul + jumlah +
 * "Hapus semua", tiap baris = ikon jenis, nama singkat, waktu/ukuran, ikon Bagikan & Hapus (target sentuh 48dp). Semua permukaan DATAR
 * (warna tipis + garis tepi, tanpa bayangan blur/kartu timbul/lapisan tekstur) supaya layar diagnostik ini tak menambah beban GPU
 * (jank tab LOGCAT: gpu 11,8-12,6 md > tenggat 11,6 md @120Hz, run 29 Nov 2026).
 */

private val SECTION_GAP = 24.dp
private val PANEL_SHAPE = RoundedCornerShape(16.dp)
private val BANNER_SHAPE = RoundedCornerShape(12.dp)

private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}

/** Menjalankan [block] dan membungkus hasilnya; [Exception] jadi kegagalan, [Error] tetap dilempar (lihat `CrashLogger.nonFatal`). */
private fun <T> attempt(block: () -> T): Result<T> =
    CrashLogger.nonFatal<Result<T>>(onFailure = { e -> Result.failure(e) }) { Result.success(block()) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogcatScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // --- Shizuku: status dipantau lewat pendengar binder/izin + dicek ulang tiap app kembali ke layar (izin bisa diberikan di app Shizuku).
    var shizuku by remember { mutableStateOf(LogcatSource.shizukuStatus()) }
    DisposableEffect(Unit) {
        val release = LogcatSource.observeShizuku { shizuku = LogcatSource.shizukuStatus() }
        val owner = context.findLifecycleOwner()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) shizuku = LogcatSource.shizukuStatus()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            release()
            owner?.lifecycle?.removeObserver(observer)
        }
    }
    val granted = shizuku == ShizukuStatus.GRANTED

    var history by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
    var historyLoaded by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var busyKind by remember { mutableStateOf<CollectKind?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<List<LogEntry>?>(null) }
    val timeFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    /** Galat dicatat mentah (error_*.txt) dan ditampilkan apa adanya di spanduk umpan balik. */
    fun fail(action: String, error: Throwable) {
        CrashLogger.logCaught(context, "LogcatScreen.$action", error)
        message = "$action gagal: ${error.message ?: error.javaClass.simpleName}"
        messageIsError = true
    }

    LaunchedEffect(reloadKey) {
        withContext(Dispatchers.IO) { attempt { LogcatSource.listHistory(context) } }
            .onSuccess { history = it }
            .onFailure { fail("Muat riwayat", it) }
        historyLoaded = true
    }

    fun startCollect(kind: CollectKind) {
        if (busyKind != null) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        busyKind = kind
        message = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) { attempt { LogcatSource.collect(context, kind) } }
            busyKind = null
            outcome
                .onSuccess { count ->
                    message = "${kind.title()}: $count baris disimpan ke riwayat."
                    messageIsError = false
                    reloadKey++
                }
                .onFailure { fail(kind.title(), it) }
        }
    }

    fun share(entry: LogEntry) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                attempt {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", LogcatSource.copyToShareFile(context, entry))
                }
            }
            prepared
                .onSuccess { uri ->
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { context.startActivity(Intent.createChooser(send, "Bagikan log")) }
                        .onFailure { fail("Bagikan", it) }
                }
                .onFailure { fail("Bagikan", it) }
        }
    }

    fun deleteEntries(entries: List<LogEntry>) {
        scope.launch {
            withContext(Dispatchers.IO) { attempt { LogcatSource.deleteEntries(context, entries) } }
                .onSuccess { removed ->
                    message = "$removed berkas dihapus."
                    messageIsError = false
                }
                .onFailure { fail("Hapus", it) }
            reloadKey++
        }
    }

    BackHandler(onBack = onBack)

    pendingDelete?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(if (targets.size == 1) "Hapus log ini?" else "Hapus ${targets.size} log?") },
            text = { Text("Berkas dihapus permanen dari Documents/VideoResizer/logs.") },
            confirmButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    pendingDelete = null
                    deleteEntries(targets)
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pendingDelete = null
                }) { Text("Batal") }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().themeBackdrop(rememberThemeBackdrop()),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Logcat Aplikasi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    DepthIconButton(
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onBack() },
                        size = 42.dp,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp)
        ) {
            item(key = "shizuku", contentType = "status") {
                ShizukuStatusPanel(
                    status = shizuku,
                    denied = LogcatSource.shizukuDeniedPermanently(),
                    onRequest = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        LogcatSource.requestShizukuPermission()
                    },
                    onOpenShizuku = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        runCatching { context.startActivity(LogcatSource.shizukuLaunchIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            .onFailure { fail("Buka Shizuku", it) }
                    }
                )
            }
            item(key = "collect", contentType = "collect") {
                CollectSection(
                    granted = granted,
                    busyKind = busyKind,
                    message = message,
                    isError = messageIsError,
                    onCollect = ::startCollect
                )
            }
            item(key = "history-header", contentType = "header") {
                HistoryHeader(
                    count = history.size,
                    onClearAll = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        pendingDelete = history
                    }
                )
            }
            if (history.isEmpty()) {
                item(key = "history-empty", contentType = "empty") { HistoryEmpty(loaded = historyLoaded) }
            } else {
                items(history, key = { it.uri.toString() }, contentType = { "entry" }) { entry ->
                    val detail = remember(entry) {
                        buildString {
                            append(timeFormat.format(Date(entry.timeMs)))
                            if (entry.sizeBytes > 0L) {
                                append(" • ")
                                append(Formatter.formatShortFileSize(context, entry.sizeBytes))
                            }
                        }
                    }
                    HistoryRow(
                        kind = entry.kind,
                        title = entry.kind?.title() ?: entry.name,
                        detail = detail,
                        onShare = { share(entry) },
                        onDelete = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pendingDelete = listOf(entry)
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- teks & ikon per jenis (khusus layar; label panjang di CollectKind dipakai header berkas)

/** Nama singkat jenis pengumpulan untuk tombol, baris riwayat, dan pesan hasil. */
private fun CollectKind.title(): String = when (this) {
    CollectKind.APP_LOG -> "Log aplikasi"
    CollectKind.ALL_BUFFERS -> "Semua buffer"
    CollectKind.GFXINFO -> "gfxinfo"
    CollectKind.MEMINFO -> "meminfo"
}

/** Satu kalimat pendek: apa isi berkasnya. */
private fun CollectKind.summary(): String = when (this) {
    CollectKind.APP_LOG -> hint
    CollectKind.ALL_BUFFERS -> "Termasuk proses sebelumnya yang sudah mati (crash lama)."
    CollectKind.GFXINFO -> "Statistik frame GPU/jank untuk membaca beban GPU."
    CollectKind.MEMINFO -> "Pemakaian memori aplikasi."
}

private fun CollectKind.icon(): ImageVector = when (this) {
    CollectKind.APP_LOG -> Icons.Filled.Description
    CollectKind.ALL_BUFFERS -> Icons.Filled.Layers
    CollectKind.GFXINFO -> Icons.Filled.Speed
    CollectKind.MEMINFO -> Icons.Filled.Memory
}

// ---------------------------------------------------------------- permukaan datar (tanpa bayangan blur / lapisan tekstur)

/** Warna dasar panel datar: tipis di atas latar tema, terbaca di tema gelap maupun terang. */
@Composable
private fun panelColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)

@Composable
private fun panelBorderColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

@Composable
private fun statusColor(status: ShizukuStatus): Color = when (status) {
    ShizukuStatus.GRANTED -> MaterialTheme.colorScheme.primary
    ShizukuStatus.NO_PERMISSION -> Color(0xFFFFB347)
    ShizukuStatus.NOT_RUNNING, ShizukuStatus.UNSUPPORTED -> MaterialTheme.colorScheme.error
}

@Composable
private fun SectionLabel(title: String, caption: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Status izin Shizuku sebagai SATU baris ringkas (ikon + "Shizuku · status" + satu kalimat); tombol aksi hanya muncul bila ada yang
 * bisa dilakukan (Izinkan / Buka). Saat sudah diizinkan, baris ini hanya konfirmasi tenang.
 */
@Composable
private fun ShizukuStatusPanel(
    status: ShizukuStatus,
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenShizuku: () -> Unit
) {
    val tone = statusColor(status)
    val headline = when (status) {
        ShizukuStatus.NOT_RUNNING -> "Tidak aktif"
        ShizukuStatus.UNSUPPORTED -> "Versi terlalu lama"
        ShizukuStatus.NO_PERMISSION -> if (denied) "Izin ditolak" else "Belum diizinkan"
        ShizukuStatus.GRANTED -> "Diizinkan"
    }
    val detail = when (status) {
        ShizukuStatus.NOT_RUNNING -> "Belum terpasang atau belum dijalankan. Hanya log aplikasi ini yang bisa dikumpulkan."
        ShizukuStatus.UNSUPPORTED -> "Perbarui Shizuku ke versi 11 atau lebih baru, lalu kembali ke sini."
        ShizukuStatus.NO_PERMISSION ->
            if (denied) "Buka Shizuku > aplikasi terotorisasi, lalu izinkan Vidsize."
            else "Shizuku aktif, tetapi Vidsize belum boleh mengambil dump log."
        ShizukuStatus.GRANTED -> "Semua buffer logcat dan dumpsys tersedia."
    }
    val actionLabel = when (status) {
        ShizukuStatus.NOT_RUNNING, ShizukuStatus.UNSUPPORTED -> "Buka"
        ShizukuStatus.NO_PERMISSION -> if (denied) "Buka" else "Izinkan"
        ShizukuStatus.GRANTED -> null
    }
    val onAction = if (status == ShizukuStatus.NO_PERMISSION && !denied) onRequest else onOpenShizuku
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = SECTION_GAP)
            .background(tone.copy(alpha = 0.12f), PANEL_SHAPE)
            .border(1.dp, tone.copy(alpha = 0.35f), PANEL_SHAPE)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = if (actionLabel != null) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = when (status) {
                ShizukuStatus.GRANTED -> Icons.Filled.CheckCircle
                ShizukuStatus.NO_PERMISSION -> Icons.Filled.Warning
                ShizukuStatus.NOT_RUNNING, ShizukuStatus.UNSUPPORTED -> Icons.Filled.Error
            },
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Shizuku · $headline",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null) {
            FilledTonalButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 16.dp)) { Text(actionLabel) }
        }
    }
}

/** Bagian "Kumpulkan log": satu tombol utama, umpan balik tepat di bawahnya, lalu dump lanjutan (Shizuku). Hasil masuk riwayat, bukan layar. */
@Composable
private fun CollectSection(
    granted: Boolean,
    busyKind: CollectKind?,
    message: String?,
    isError: Boolean,
    onCollect: (CollectKind) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = SECTION_GAP), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Kumpulkan log", "Satu ketukan menyimpan satu berkas ke riwayat. Isi log tidak ditampilkan di layar.")
        PrimaryCollectButton(
            busy = busyKind == CollectKind.APP_LOG,
            enabled = busyKind == null,
            onClick = { onCollect(CollectKind.APP_LOG) }
        )
        if (message != null) FeedbackBanner(message = message, isError = isError)
        AdvancedCollectPanel(granted = granted, busyKind = busyKind, onCollect = onCollect)
    }
}

@Composable
private fun PrimaryCollectButton(busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
            } else {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Text(
                if (busy) "Mengumpulkan…" else "Kumpulkan log aplikasi",
                modifier = Modifier.padding(start = 10.dp),
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            CollectKind.APP_LOG.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

/** Hasil terakhir (sukses/galat) sebagai spanduk ber-ikon; dibacakan pembaca layar saat muncul. */
@Composable
private fun FeedbackBanner(message: String, isError: Boolean) {
    val tone = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tone.copy(alpha = 0.12f), BANNER_SHAPE)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isError) Icons.Filled.Error else Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(20.dp)
        )
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Panel "Dump lanjutan" (semua buffer, gfxinfo, meminfo). Selalu tampil supaya pilihannya terlihat; baris nonaktif + keterangan
 * "Butuh izin Shizuku" selama belum [granted] (dulu disembunyikan sehingga user tak tahu opsi itu ada).
 */
@Composable
private fun AdvancedCollectPanel(granted: Boolean, busyKind: CollectKind?, onCollect: (CollectKind) -> Unit) {
    val kinds = remember { CollectKind.entries.filter { it.viaShizuku } }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(panelColor(), PANEL_SHAPE)
            .border(1.dp, panelBorderColor(), PANEL_SHAPE)
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Dump lanjutan",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!granted) {
                Text("Butuh izin Shizuku", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        kinds.forEach { kind ->
            HorizontalDivider(color = panelBorderColor())
            AdvancedCollectRow(
                kind = kind,
                available = granted,
                enabled = granted && busyKind == null,
                busy = busyKind == kind,
                onClick = { onCollect(kind) }
            )
        }
    }
}

@Composable
private fun AdvancedCollectRow(kind: CollectKind, available: Boolean, enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dim = !available
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = kind.icon(),
            contentDescription = null,
            tint = if (dim) scheme.onSurface.copy(alpha = 0.38f) else scheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                kind.title(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (dim) scheme.onSurface.copy(alpha = 0.38f) else scheme.onSurface
            )
            Text(
                kind.summary(),
                style = MaterialTheme.typography.bodySmall,
                color = if (dim) scheme.onSurfaceVariant.copy(alpha = 0.6f) else scheme.onSurfaceVariant
            )
        }
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = if (dim) Icons.Filled.Lock else Icons.Filled.Download,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = if (dim) 0.5f else 1f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Judul riwayat + jumlah + "Hapus semua" dalam satu baris; lokasi simpan sebagai keterangan satu kalimat di bawahnya. */
@Composable
private fun HistoryHeader(count: Int, onClearAll: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Riwayat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (count > 0) {
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (count > 0) {
                    TextButton(onClick = onClearAll) { Text("Hapus semua", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        Text(
            "Documents/VideoResizer/logs · maks ${LogcatSource.MAX_HISTORY} terakhir",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HistoryEmpty(loaded: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Filled.FolderOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(36.dp)
        )
        Text(
            if (loaded) "Belum ada log" else "Memuat riwayat…",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (loaded) {
            Text(
                "Tekan “Kumpulkan log aplikasi”; berkasnya muncul di sini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Satu baris riwayat (datar): ikon jenis, nama singkat, waktu • ukuran, ikon Bagikan & Hapus (48dp), garis pemisah. */
@Composable
private fun HistoryRow(kind: CollectKind?, title: String, detail: String, onShare: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(scheme.primary.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = kind?.icon() ?: Icons.Filled.Description,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = "Bagikan $title", tint = scheme.onSurface)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Hapus $title", tint = scheme.error)
            }
        }
        HorizontalDivider(color = panelBorderColor())
    }
}
