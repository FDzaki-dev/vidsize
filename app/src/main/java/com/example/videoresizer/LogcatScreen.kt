package com.example.videoresizer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.videoresizer.ui.theme.DepthCard
import com.example.videoresizer.ui.theme.DepthChip
import com.example.videoresizer.ui.theme.DepthChipFlow
import com.example.videoresizer.ui.theme.DepthIconButton
import com.example.videoresizer.ui.theme.GpuCachedLayer
import com.example.videoresizer.ui.theme.depthCardLayerMargin
import com.example.videoresizer.ui.theme.rememberThemeBackdrop
import com.example.videoresizer.ui.theme.themeBackdrop
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Batch 106: tab "Logcat Aplikasi" — log app sendiri (`logcat --pid`) tanpa izin khusus; dengan izin Shizuku juga semua buffer + proses
 * sebelumnya (`--uid`) dan dump gfxinfo/meminfo (data GPU/jank & memori dari `dumpsys`, yang hanya bisa dibaca uid shell).
 * Sengaja DATAR (daftar baris teks biasa, tanpa kartu timbul per baris) supaya layar diagnostik ini sendiri tak menambah beban GPU.
 */

private const val DUMP_MAX_LINES = 20_000
private const val COPY_MAX_LINES = 1_500
private const val FLUSH_INTERVAL_MS = 250L
private val LEVEL_LABELS = listOf("V", "D", "I", "W", "E")

private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}

/**
 * Membaca keluaran `logcat` terus-menerus (atau sekali bila [follow] false) dan menyerahkan potret [LogcatSource.MAX_LINES] baris terakhir
 * ke [onLines] paling cepat tiap [FLUSH_INTERVAL_MS] (tanpa badai rekomposisi). Mengembalikan pesan galat, atau null bila selesai/dibatalkan.
 * Proses dihentikan saat coroutine dibatalkan (layar ditutup / mode diganti).
 */
private suspend fun streamLogcat(follow: Boolean, viaShizuku: Boolean, onLines: (List<LogLine>) -> Unit): String? {
    val cmd = LogcatSource.logcatCommand(viaShizuku, follow)
    // Memulai proses (fork / binder ke Shizuku) = I/O: di luar utas utama.
    val process = try {
        withContext(Dispatchers.IO) { if (viaShizuku) LogcatSource.startShizuku(cmd) else LogcatSource.startPlain(cmd) }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        return e.message ?: e.javaClass.simpleName
    }
    val buffer = ArrayDeque<LogLine>()
    val lock = Any()
    var seq = 0L
    var dirty = false
    var failure: String? = null
    coroutineScope {
        val reader = launch(Dispatchers.IO) {
            try {
                process.inputStream.bufferedReader().useLines { all ->
                    for (raw in all) {
                        synchronized(lock) {
                            buffer.addLast(LogcatSource.parse(seq++, raw))
                            if (buffer.size > LogcatSource.MAX_LINES) buffer.removeFirst()
                            dirty = true
                        }
                    }
                }
            } catch (e: IOException) {
                // Proses dihentikan saat layar ditutup = EOF/IOException yang wajar; selain itu tampilkan pesannya.
                if (isActive) failure = e.message
            }
        }
        val ticker = launch(Dispatchers.Default) {
            while (isActive) {
                delay(FLUSH_INTERVAL_MS)
                val snapshot = synchronized(lock) { if (dirty) buffer.toList().also { dirty = false } else null }
                if (snapshot != null) onLines(snapshot)
            }
        }
        try {
            reader.join()
        } finally {
            process.destroy()
            ticker.cancel()
        }
        onLines(synchronized(lock) { buffer.toList() })
    }
    return failure
}

/** Menjalankan satu perintah dump lewat Shizuku sampai selesai; hanya [DUMP_MAX_LINES] baris terakhir yang disimpan. */
private fun runDumpBlocking(cmd: List<String>): Pair<List<LogLine>, String?> {
    val process = try {
        LogcatSource.startShizuku(cmd)
    } catch (e: Exception) {
        return emptyList<LogLine>() to (e.message ?: e.javaClass.simpleName)
    }
    val out = ArrayDeque<LogLine>()
    var seq = 0L
    var failure: String? = null
    try {
        process.inputStream.bufferedReader().useLines { all ->
            for (raw in all) {
                out.addLast(LogLine(seq++, raw, null))
                if (out.size > DUMP_MAX_LINES) out.removeFirst()
            }
        }
    } catch (e: IOException) {
        failure = e.message
    } finally {
        process.destroy()
    }
    return out.toList() to failure
}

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

    var live by rememberSaveable { mutableStateOf(true) }
    var viaShizukuPref by rememberSaveable { mutableStateOf(false) }
    var follow by rememberSaveable { mutableStateOf(true) }
    var minLevel by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var reloadKey by remember { mutableIntStateOf(0) }
    var clearBefore by remember { mutableLongStateOf(0L) }
    var lines by remember { mutableStateOf<List<LogLine>>(emptyList()) }
    var streamError by remember { mutableStateOf<String?>(null) }
    var dumpTitle by remember { mutableStateOf<String?>(null) }
    var dumpPrefix by remember { mutableStateOf("logcat") }
    var dumpLines by remember { mutableStateOf<List<LogLine>?>(null) }
    var dumpBusy by remember { mutableStateOf(false) }
    val useShizuku = viaShizukuPref && granted

    LaunchedEffect(live, useShizuku, reloadKey) {
        streamError = null
        lines = emptyList()
        clearBefore = 0L
        streamError = streamLogcat(follow = live, viaShizuku = useShizuku, onLines = { lines = it })
    }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun runDump(kind: DumpKind) {
        if (dumpBusy) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        dumpBusy = true
        scope.launch {
            val (result, error) = withContext(Dispatchers.IO) { runDumpBlocking(LogcatSource.dumpCommand(kind, context.packageName)) }
            dumpBusy = false
            if (error != null && result.isEmpty()) {
                toast("Dump gagal: $error")
            } else {
                dumpTitle = kind.label
                dumpPrefix = kind.filePrefix
                dumpLines = result
            }
        }
    }

    val dump = dumpLines
    val shown: List<LogLine> = dump ?: lines
    val filtered = remember(shown, dump, minLevel, query, clearBefore) {
        shown.filter { line ->
            line.seq >= clearBefore &&
                (dump != null || minLevel == 0 || line.level == null || LogcatSource.severity(line.level) >= minLevel) &&
                (query.isBlank() || line.text.contains(query, ignoreCase = true))
        }
    }
    val bodyText = { limit: Int -> filtered.takeLast(limit).joinToString("\n") { it.text } }

    val listState = rememberLazyListState()
    LaunchedEffect(filtered.size, follow, dump) {
        if (follow && dump == null && filtered.isNotEmpty()) listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
    }

    BackHandler(enabled = true) { if (dump != null) dumpLines = null else onBack() }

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
            state = listState,
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            item(key = "controls", contentType = "controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GpuCachedLayer(margin = depthCardLayerMargin(), modifier = Modifier.fillMaxWidth()) {
                        ShizukuCard(
                            status = shizuku,
                            denied = LogcatSource.shizukuDeniedPermanently(),
                            busy = dumpBusy,
                            onRequest = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                LogcatSource.requestShizukuPermission()
                            },
                            onOpenShizuku = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                runCatching { context.startActivity(LogcatSource.shizukuLaunchIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            },
                            onDump = ::runDump
                        )
                    }
                    DepthChipFlow(spacing = 8.dp, cached = true) {
                        LEVEL_LABELS.forEachIndexed { index, label ->
                            DepthChip(
                                selected = minLevel == index,
                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); minLevel = index },
                                label = { Text(if (index == 0) "Semua" else "≥ $label") }
                            )
                        }
                        DepthChip(
                            selected = live,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); live = !live },
                            label = { Text("Live") }
                        )
                        DepthChip(
                            selected = follow,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); follow = !follow },
                            label = { Text("Ikuti ujung") }
                        )
                        DepthChip(
                            selected = useShizuku,
                            enabled = granted,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viaShizukuPref = !viaShizukuPref },
                            label = { Text("Semua buffer (Shizuku)") }
                        )
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Cari di log…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("logcat", bodyText(COPY_MAX_LINES)))
                            toast("Disalin (maks $COPY_MAX_LINES baris terakhir)")
                        }) { Text("Salin") }
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val title = dumpTitle?.takeIf { dump != null } ?: "logcat"
                            CrashLogger.logRaw(context, if (dump != null) dumpPrefix else "logcat", LogcatSource.headerFor(context, title) + bodyText(Int.MAX_VALUE))
                            toast("Disimpan ke Documents/VideoResizer/logs")
                        }) { Text("Simpan") }
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val prefix = if (dump != null) dumpPrefix else "logcat"
                            val content = LogcatSource.headerFor(context, dumpTitle?.takeIf { dump != null } ?: "logcat") + bodyText(Int.MAX_VALUE)
                            scope.launch {
                                val file = withContext(Dispatchers.IO) { LogcatSource.writeShareFile(context, prefix, content) }
                                if (file == null) {
                                    toast("Gagal menyiapkan berkas")
                                } else {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val send = Intent(Intent.ACTION_SEND)
                                        .setType("text/plain")
                                        .putExtra(Intent.EXTRA_STREAM, uri)
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    runCatching { context.startActivity(Intent.createChooser(send, "Bagikan log")) }
                                }
                            }
                        }) { Text("Bagikan") }
                        TextButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (dump != null) dumpLines = null else clearBefore = (lines.lastOrNull()?.seq ?: -1L) + 1L
                        }) { Text(if (dump != null) "Tutup dump" else "Bersihkan") }
                        if (dump == null && !live) {
                            TextButton(onClick = { reloadKey++ }) { Text("Muat ulang") }
                        }
                    }
                    val info = streamError?.let { "Gagal membaca logcat: $it" }
                        ?: (dumpTitle?.takeIf { dump != null }?.let { "Dump: $it — ${filtered.size} baris" })
                        ?: "${filtered.size} baris" + if (useShizuku) " • semua buffer (uid app)" else " • proses ini"
                    Text(
                        info,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (streamError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
            items(filtered, key = { it.seq }, contentType = { "line" }) { line ->
                Text(
                    line.text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = levelColor(line.level),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun levelColor(level: Char?): Color = when (level) {
    'E', 'F' -> MaterialTheme.colorScheme.error
    'W' -> Color(0xFFFFB347)
    'I' -> MaterialTheme.colorScheme.primary
    'D' -> MaterialTheme.colorScheme.onBackground
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Kartu status izin Shizuku + tombol dump (aktif hanya bila izin diberikan). */
@Composable
private fun ShizukuCard(
    status: ShizukuStatus,
    denied: Boolean,
    busy: Boolean,
    onRequest: () -> Unit,
    onOpenShizuku: () -> Unit,
    onDump: (DumpKind) -> Unit
) {
    DepthCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Dump via Shizuku", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                when (status) {
                    ShizukuStatus.NOT_RUNNING -> "Shizuku belum terpasang atau belum dijalankan. Tanpa Shizuku, tab ini hanya menampilkan log proses app ini."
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
                ShizukuStatus.GRANTED ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        DumpKind.entries.forEach { kind ->
                            OutlinedButton(
                                onClick = { onDump(kind) },
                                enabled = !busy,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(kind.label, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        }
                    }
            }
        }
    }
}
