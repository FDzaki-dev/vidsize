package com.example.videoresizer

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process as AndroidProcess
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import rikka.shizuku.Shizuku

/**
 * Sumber data tab Logcat Aplikasi — berkas mesin (non-UI) yang mandiri. TANPA aliran langsung (Batch 107): tiap permintaan
 * menjalankan perintah SEKALI, lalu menulis keluarannya ke satu berkas di `Documents/VideoResizer/logs` lewat MediaStore;
 * berkas-berkas itu = riwayat pengumpulan yang ditampilkan layar. Dua jalur:
 *  - biasa: `logcat -d --pid=<pid>` dijalankan app sendiri (Android hanya memberi log milik app itu sendiri; tanpa izin khusus);
 *  - Shizuku: perintah dijalankan sebagai `shell` (uid 2000) sehingga bisa membaca semua buffer + `--uid` (termasuk proses
 *    sebelumnya) dan memanggil `dumpsys` (gfxinfo/meminfo) — butuh izin Shizuku yang diberikan pengguna.
 * Keluaran dibaca baris demi baris; hanya [MAX_LINES] baris TERAKHIR yang dipertahankan.
 */

/** Status Shizuku untuk UI. */
enum class ShizukuStatus { NOT_RUNNING, UNSUPPORTED, NO_PERMISSION, GRANTED }

/**
 * Jenis pengumpulan log. [filePrefix] = awalan nama berkas sekaligus penentu jenis saat riwayat dibaca ulang dari nama berkas
 * (nama lama Batch 106 dipertahankan supaya berkas lama tetap muncul); [viaShizuku] = hanya bisa lewat izin Shizuku.
 */
enum class CollectKind(val label: String, val hint: String, val filePrefix: String, val viaShizuku: Boolean) {
    APP_LOG("Kumpulkan log aplikasi", "Log proses app ini; tanpa izin khusus.", "logcat", false),
    ALL_BUFFERS("Semua buffer + proses sebelumnya", "Semua buffer logcat milik app, termasuk proses yang sudah mati (crash lama).", "dump_logcat", true),
    GFXINFO("gfxinfo (GPU/jank)", "Statistik frame GPU/jank dari dumpsys; dasar membaca beban GPU.", "dump_gfxinfo", true),
    MEMINFO("meminfo", "Pemakaian memori app dari dumpsys.", "dump_meminfo", true)
}

/** Satu entri riwayat: berkas hasil pengumpulan. [kind] null bila awalan nama tak dikenal; [sizeBytes] 0 bila MediaStore belum mengisinya. */
class LogEntry(val uri: Uri, val name: String, val kind: CollectKind?, val sizeBytes: Long, val timeMs: Long)

object LogcatSource {

    /** Jumlah baris terakhir yang disimpan per pengumpulan (membatasi memori; baris terbaru paling berguna). */
    const val MAX_LINES = 20_000

    /** Riwayat dipangkas ke sejumlah ini (terbaru dipertahankan) setiap selesai mengumpulkan. */
    const val MAX_HISTORY = 30

    private const val TAG = "LogcatSource"

    /** Folder yang sama dengan `CrashLogger` (konstanta dikembarkan: berkas ini sengaja mandiri). */
    private const val RELATIVE_DIR = "Documents/VideoResizer/logs/"
    private const val SHARE_DIR = "logcat"
    private const val SHARE_KEEP = 4

    // ------------------------------------------------------------------ perintah

    fun collectCommand(kind: CollectKind, packageName: String): List<String> = when (kind) {
        CollectKind.APP_LOG -> listOf("logcat", "-v", "threadtime", "-d", "--pid=${AndroidProcess.myPid()}")
        CollectKind.ALL_BUFFERS -> listOf("logcat", "-v", "threadtime", "-d", "-b", "all", "--uid=${AndroidProcess.myUid()}")
        CollectKind.GFXINFO -> listOf("dumpsys", "gfxinfo", packageName, "framestats")
        CollectKind.MEMINFO -> listOf("dumpsys", "meminfo", packageName)
    }

    // ------------------------------------------------------------------ proses

    /** Proses biasa; stderr digabung ke stdout. */
    fun startPlain(cmd: List<String>): Process = ProcessBuilder(cmd).redirectErrorStream(true).start()

    /**
     * Proses `shell` lewat Shizuku. `Shizuku.newProcess` bersifat private sejak API 13 (jalur resmi = UserService/AIDL); dipanggil lewat
     * refleksi supaya tak butuh AIDL + servis terpisah. stderr digabung lewat `sh -c "... 2>&1"`. Melempar bila Shizuku tak siap.
     */
    fun startShizuku(cmd: List<String>): Process {
        val line = cmd.joinToString(" ") { quote(it) } + " 2>&1"
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        val remote = try {
            method.invoke(null, arrayOf("sh", "-c", line), null, null)
        } catch (e: java.lang.reflect.InvocationTargetException) {
            throw e.targetException ?: e
        }
        return remote as Process
    }

    private fun quote(arg: String): String = "'" + arg.replace("'", "'\\''") + "'"

    // ------------------------------------------------------------------ Shizuku

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 4106

    fun shizukuStatus(): ShizukuStatus = try {
        when {
            !Shizuku.pingBinder() -> ShizukuStatus.NOT_RUNNING
            Shizuku.isPreV11() -> ShizukuStatus.UNSUPPORTED
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuStatus.GRANTED
            else -> ShizukuStatus.NO_PERMISSION
        }
    } catch (_: Throwable) {
        ShizukuStatus.NOT_RUNNING
    }

    /** True bila pengguna sudah menolak (centang "jangan tanya lagi"): izin harus diberikan manual di aplikasi Shizuku. */
    fun shizukuDeniedPermanently(): Boolean = try {
        Shizuku.shouldShowRequestPermissionRationale()
    } catch (_: Throwable) {
        false
    }

    fun requestShizukuPermission() {
        runCatching { Shizuku.requestPermission(REQUEST_CODE) }
    }

    /** Memasang pendengar perubahan Shizuku (binder tiba/mati, hasil izin); mengembalikan fungsi pelepas. */
    fun observeShizuku(onChange: () -> Unit): () -> Unit {
        val permission = Shizuku.OnRequestPermissionResultListener { _, _ -> onChange() }
        val received = Shizuku.OnBinderReceivedListener { onChange() }
        val dead = Shizuku.OnBinderDeadListener { onChange() }
        runCatching {
            Shizuku.addRequestPermissionResultListener(permission)
            Shizuku.addBinderReceivedListenerSticky(received)
            Shizuku.addBinderDeadListener(dead)
        }
        return {
            runCatching {
                Shizuku.removeRequestPermissionResultListener(permission)
                Shizuku.removeBinderReceivedListener(received)
                Shizuku.removeBinderDeadListener(dead)
            }
        }
    }

    /** Intent untuk membuka aplikasi Shizuku, atau halaman unduhnya bila belum terpasang. */
    fun shizukuLaunchIntent(context: Context): Intent =
        context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))

    // ------------------------------------------------------------------ kumpulkan

    /**
     * Menjalankan [kind] SEKALI lalu menyimpan keluarannya sebagai berkas baru di riwayat; mengembalikan jumlah baris yang tersimpan
     * (di luar header). Memblokir: panggil dari Dispatchers.IO. Melempar [IOException] bila keluaran kosong atau berkas gagal dibuat
     * (berkas setengah jadi dihapus). Pemangkasan riwayat bersifat best-effort dan tak pernah menggagalkan pengumpulan.
     */
    fun collect(context: Context, kind: CollectKind): Int {
        val lines = readTail(kind, context.packageName)
        writeLog(context, kind, lines)
        runCatching { trimHistory(context) }.onFailure { Log.e(TAG, "trimHistory", it) }
        return lines.size
    }

    /** Membaca keluaran perintah sampai habis; hanya [MAX_LINES] baris terakhir yang disimpan di memori. */
    private fun readTail(kind: CollectKind, packageName: String): List<String> {
        val cmd = collectCommand(kind, packageName)
        val process = if (kind.viaShizuku) startShizuku(cmd) else startPlain(cmd)
        val tail = ArrayDeque<String>()
        try {
            process.inputStream.bufferedReader().useLines { all ->
                for (raw in all) {
                    tail.addLast(raw)
                    if (tail.size > MAX_LINES) tail.removeFirst()
                }
            }
        } finally {
            process.destroy()
        }
        if (tail.isEmpty()) throw IOException("Perintah tidak menghasilkan baris apa pun")
        return tail
    }

    /** Menulis [lines] (+ header) ke `<awalan>_<ts>_<uuid>.txt` lewat MediaStore, ditulis berpenyangga; berkas gagal = dihapus. */
    private fun writeLog(context: Context, kind: CollectKind, lines: List<String>) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(FileColumns.DISPLAY_NAME, "${kind.filePrefix}_${stamp}_${UUID.randomUUID()}.txt")
            put(FileColumns.MIME_TYPE, "text/plain")
            put(FileColumns.RELATIVE_PATH, RELATIVE_DIR)
        }
        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
            ?: throw IOException("MediaStore menolak membuat berkas")
        var complete = false
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Gagal membuka berkas keluaran")
            out.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(headerFor(context, kind.label))
                for (line in lines) {
                    writer.write(line)
                    writer.newLine()
                }
            }
            complete = true
        } finally {
            if (!complete) resolver.delete(uri, null, null)
        }
    }

    private fun headerFor(context: Context, title: String): String {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        return buildString {
            appendLine("=== Vidsize $title ===")
            appendLine("Timestamp: ${Date()}")
            appendLine("App version: ${info?.versionName}")
            appendLine("OS: Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            appendLine("Device model: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            appendLine()
        }
    }

    // ------------------------------------------------------------------ riwayat

    /** Riwayat = berkas `logcat_*`/`dump_*` milik app ini di folder log, terbaru dulu. Melempar bila MediaStore menolak kueri. */
    fun listHistory(context: Context): List<LogEntry> {
        val projection = arrayOf(FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.SIZE, FileColumns.DATE_ADDED)
        val selection = "${FileColumns.RELATIVE_PATH} = ? AND (${FileColumns.DISPLAY_NAME} LIKE ? OR ${FileColumns.DISPLAY_NAME} LIKE ?)"
        val args = arrayOf(RELATIVE_DIR, "logcat_%.txt", "dump_%.txt")
        val entries = ArrayList<LogEntry>()
        context.contentResolver.query(
            MediaStore.Files.getContentUri("external"), projection, selection, args, "${FileColumns.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(FileColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(FileColumns.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(FileColumns.DATE_ADDED)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn) ?: continue
                entries.add(
                    LogEntry(
                        uri = MediaStore.Files.getContentUri("external", cursor.getLong(idColumn)),
                        name = name,
                        kind = CollectKind.entries.firstOrNull { name.startsWith("${it.filePrefix}_") },
                        sizeBytes = cursor.getLong(sizeColumn),
                        timeMs = cursor.getLong(dateColumn) * 1000L
                    )
                )
            }
        }
        return entries
    }

    /** Menghapus [entries] dari riwayat; mengembalikan jumlah berkas yang benar-benar terhapus. */
    fun deleteEntries(context: Context, entries: List<LogEntry>): Int {
        var removed = 0
        for (entry in entries) removed += context.contentResolver.delete(entry.uri, null, null)
        return removed
    }

    private fun trimHistory(context: Context) {
        val stale = listHistory(context).drop(MAX_HISTORY)
        if (stale.isNotEmpty()) deleteEntries(context, stale)
    }

    /**
     * Menyalin berkas riwayat ke cache (disalurkan berpenyangga, tanpa memuat seluruh isi ke memori) supaya bisa dibagikan lewat
     * FileProvider (path `cache` di file_paths.xml). URI MediaStore tak bisa diberi izin baca ke app lain (SecurityException, Batch 40).
     * Melempar [IOException] bila folder/berkas tak bisa dibuat atau dibuka.
     */
    fun copyToShareFile(context: Context, entry: LogEntry): File {
        val dir = File(context.cacheDir, SHARE_DIR)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Gagal membuat folder cache")
        dir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() }?.dropLast(SHARE_KEEP)?.forEach { stale ->
            if (!stale.delete()) Log.w(TAG, "copyToShareFile: gagal menghapus ${stale.name}")
        }
        val target = File(dir, entry.name)
        val source = context.contentResolver.openInputStream(entry.uri) ?: throw IOException("Gagal membuka ${entry.name}")
        source.use { input -> target.outputStream().buffered().use { sink -> input.copyTo(sink) } }
        return target
    }
}
