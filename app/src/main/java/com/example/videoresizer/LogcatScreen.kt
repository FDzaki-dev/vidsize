package com.example.videoresizer

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.videoresizer.ui.theme.DepthCard
import com.example.videoresizer.ui.theme.DepthIconButton
import com.example.videoresizer.ui.theme.GpuCachedLayer
import com.example.videoresizer.ui.theme.depthCardLayerMargin
import com.example.videoresizer.ui.theme.rememberThemeBackdrop
import com.example.videoresizer.ui.theme.themeBackdrop
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Batch 107: tab "Logcat Aplikasi" TANPA tampilan log langsung. Sebelumnya (Batch 106) layar mengalirkan `logcat` hidup + "Ikuti ujung";
 * log sentuhan milik app sendiri (VRI[MainActivity] enqueueInputEvent) ikut masuk daftar tiap jari menyentuh layar, sehingga daftar
 * terus terseret ke bawah dan tab tak bisa dipakai. Kini layar hanya memuat tiga hal: (1) status izin Shizuku, (2) tombol aksi
 * pengumpulan log (sekali tekan = satu berkas), (3) riwayat berkas hasil pengumpulan (bagikan / hapus). Daftar DATAR (tanpa kartu
 * timbul per baris) supaya layar diagnostik ini sendiri tak menambah beban GPU; kartu atas memakai `GpuCachedLayer`.
 */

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

    /** Galat dicatat mentah (error_*.txt) dan ditampilkan apa adanya di kartu aksi. */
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
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        busyKind = kind
        message = null
        scope.launch {
            val outcome = withContext(Dispatchers.IO) { attempt { LogcatSource.collect(context, kind) } }
            busyKind = null
            outcome
                .onSuccess { count ->
                    message = "${kind.label}: $count baris disimpan ke riwayat."
                    messageIsError = false
                    reloadKey++
                }
                .onFailure { fail(kind.label, it) }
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            item(key = "shizuku", contentType = "card") {
                GpuCachedLayer(margin = depthCardLayerMargin(), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    ShizukuStatusCard(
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
            }
            item(key = "collect", contentType = "card") {
                GpuCachedLayer(margin = depthCardLayerMargin(), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    CollectCard(
                        granted = granted,
                        busyKind = busyKind,
                        message = message,
                        isError = messageIsError,
                        onCollect = ::startCollect
                    )
                }
            }
            item(key = "history-header", contentType = "header") {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Riwayat pengumpulan (${history.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Tersimpan di Documents/VideoResizer/logs, maks ${LogcatSource.MAX_HISTORY} terakhir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (history.isNotEmpty()) {
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pendingDelete = history
                        }) { Text("Hapus semua", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            if (history.isEmpty()) {
                item(key = "history-empty", contentType = "empty") {
                    Text(
                        if (historyLoaded) "Belum ada log yang dikumpulkan. Tekan salah satu tombol di atas; hasilnya muncul di sini."
                        else "Memuat riwayat…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(history, key = { it.uri.toString() }, contentType = { "entry" }) { entry ->
                    val detail = buildString {
                        append(timeFormat.format(Date(entry.timeMs)))
                        if (entry.sizeBytes > 0L) {
                            append(" • ")
                            append(Formatter.formatShortFileSize(context, entry.sizeBytes))
                        }
                    }
                    HistoryRow(
                        title = entry.kind?.label ?: entry.name,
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

@Composable
private fun statusColor(status: ShizukuStatus): Color = when (status) {
    ShizukuStatus.GRANTED -> MaterialTheme.colorScheme.primary
    ShizukuStatus.NO_PERMISSION -> Color(0xFFFFB347)
    ShizukuStatus.NOT_RUNNING, ShizukuStatus.UNSUPPORTED -> MaterialTheme.colorScheme.error
}

/** Kartu status izin Shizuku: label status + penjelasan + satu aksi (minta izin / buka Shizuku) bila perlu. */
@Composable
private fun ShizukuStatusCard(
    status: ShizukuStatus,
    denied: Boolean,
    onRequest: () -> Unit,
    onOpenShizuku: () -> Unit
) {
    DepthCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Status Shizuku", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "● " + when (status) {
                    ShizukuStatus.NOT_RUNNING -> "Tidak aktif"
                    ShizukuStatus.UNSUPPORTED -> "Versi terlalu lama"
                    ShizukuStatus.NO_PERMISSION -> if (denied) "Izin ditolak" else "Belum diizinkan"
                    ShizukuStatus.GRANTED -> "Diizinkan"
                },
                fontWeight = FontWeight.Bold,
                color = statusColor(status)
            )
            Text(
                when (status) {
                    ShizukuStatus.NOT_RUNNING -> "Shizuku belum terpasang atau belum dijalankan. Tanpa Shizuku, hanya log aplikasi ini yang bisa dikumpulkan."
                    ShizukuStatus.UNSUPPORTED -> "Versi Shizuku terlalu lama (pra-v11). Perbarui Shizuku lalu kembali ke sini."
                    ShizukuStatus.NO_PERMISSION ->
                        if (denied) "Izin ditolak permanen. Buka Shizuku > aplikasi terotorisasi, lalu izinkan Vidsize."
                        else "Shizuku aktif, tetapi Vidsize belum diizinkan membaca/dump log."
                    ShizukuStatus.GRANTED -> "Shizuku aktif dan izin diberikan: semua buffer logcat + dumpsys tersedia."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (status) {
                ShizukuStatus.NOT_RUNNING, ShizukuStatus.UNSUPPORTED ->
                    OutlinedButton(onClick = onOpenShizuku) { Text("Buka Shizuku") }
                ShizukuStatus.NO_PERMISSION ->
                    if (denied) OutlinedButton(onClick = onOpenShizuku) { Text("Buka Shizuku") }
                    else OutlinedButton(onClick = onRequest) { Text("Izinkan Shizuku") }
                ShizukuStatus.GRANTED -> Unit
            }
        }
    }
}

/** Kartu aksi: satu tombol per jenis pengumpulan; opsi Shizuku baru muncul setelah izin diberikan. Hasilnya masuk riwayat, bukan ke layar. */
@Composable
private fun CollectCard(
    granted: Boolean,
    busyKind: CollectKind?,
    message: String?,
    isError: Boolean,
    onCollect: (CollectKind) -> Unit
) {
    DepthCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Kumpulkan log", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Satu tekan = satu berkas masuk ke riwayat di bawah. Isi log tidak ditampilkan di layar ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CollectKind.entries.filter { granted || !it.viaShizuku }.forEach { kind ->
                CollectOption(
                    kind = kind,
                    busy = busyKind == kind,
                    enabled = busyKind == null,
                    onClick = { onCollect(kind) }
                )
            }
            if (!granted) {
                Text(
                    "Opsi lain (semua buffer, gfxinfo, meminfo) terbuka setelah Shizuku diizinkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (message != null) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CollectOption(kind: CollectKind, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val label = if (busy) "Mengumpulkan…" else kind.label
        if (kind.viaShizuku) {
            OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label) }
        } else {
            Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label) }
        }
        Text(kind.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Satu baris riwayat (datar): judul jenis, waktu • ukuran, aksi Bagikan / Hapus, garis pemisah. */
@Composable
private fun HistoryRow(title: String, detail: String, onShare: () -> Unit, onDelete: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onShare) { Text("Bagikan") }
            TextButton(onClick = onDelete) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }
}
