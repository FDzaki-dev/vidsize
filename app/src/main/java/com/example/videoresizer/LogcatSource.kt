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
 * Sumber data tab Logcat Aplikasi — berkas mesin (non-UI) yang mandiri. TANPA aliran langsung (Batch 107); SATU tombol = SATU paket
 * lengkap (Batch 109): [LogcatSource.collect] menjalankan semua bagian yang tersedia lalu menulisnya ke SATU berkas di
 * `Documents/VideoResizer/logs` lewat MediaStore; berkas-berkas itu = riwayat pengumpulan yang ditampilkan layar. Dua jalur:
 *  - biasa: `logcat -d --pid=<pid>` dijalankan app sendiri (Android hanya memberi log milik app itu sendiri; tanpa izin khusus);
 *  - Shizuku: perintah dijalankan sebagai `shell` (uid 2000) sehingga bisa membaca semua buffer + `--uid` (termasuk proses
 *    sebelumnya) dan memanggil `dumpsys` (gfxinfo/meminfo) — butuh izin Shizuku yang diberikan pengguna.
 * Keluaran dibaca baris demi baris; hanya [MAX_LINES] baris TERAKHIR per bagian yang dipertahankan.
 *
 * Penanda proyek (Batch 134, supaya berkas dari proyek lain tak tertukar): nama berkas berawalan `Vidsize_logcat_`, header memuat
 * app + package, judul bagian membawa [APP_MARKER], dan SETIAP baris bagian logcat diawali [LINE_MARKER] (isi baris tetap mentah).
 */

/** Status Shizuku untuk UI. */
enum class ShizukuStatus { NOT_RUNNING, UNSUPPORTED, NO_PERMISSION, GRANTED }

/** Bagian paket log. [title] = judul penanda bagian di dalam berkas; [viaShizuku] = hanya bisa lewat izin Shizuku. */
enum class LogSection(val title: String, val viaShizuku: Boolean) {
    APP_LOG("logcat proses ini (--pid)", false),
    ALL_BUFFERS("logcat semua buffer + proses sebelumnya (-b all --uid)", true),
    GFXINFO("dumpsys gfxinfo framestats (GPU/jank)", true),
    MEMINFO("dumpsys meminfo (memori)", true)
}

/** Hasil satu pengumpulan: [lines] = baris isi yang tersimpan (di luar header/penanda), [failedSections] = bagian yang gagal (rinciannya di berkas). */
class CollectResult(val lines: Int, val failedSections: Int)

/** Satu entri riwayat: berkas hasil pengumpulan. [sizeBytes] 0 bila MediaStore belum mengisinya. */
class LogEntry(val uri: Uri, val name: String, val sizeBytes: Long, val timeMs: Long)

/** Hasil satu bagian: [error] null = sukses dengan [lines] tak kosong. */
private class SectionResult(val section: LogSection, val lines: List<String>, val error: Exception?)

object LogcatSource {

    /** Jumlah baris terakhir yang disimpan per pengumpulan (membatasi memori; baris terbaru paling berguna). */
    const val MAX_LINES = 20_000

    /** Riwayat dipangkas ke sejumlah ini (terbaru dipertahankan) setiap selesai mengumpulkan. */
    const val MAX_HISTORY = 30

    /** Tag log seragam berawalan "Vidsize" (Batch 134): baris `Log.*` app ini mudah disaring dari proyek lain. */
    private const val TAG = "VidsizeLogcatSource"

    /** Nama proyek sebagai penanda (Batch 134): ada di nama berkas, header, judul bagian, dan awalan tiap baris logcat. */
    const val APP_MARKER = "Vidsize"

    /** Awalan yang ditempel pada SETIAP baris bagian logcat di berkas paket; isi baris sesudahnya tetap mentah. */
    const val LINE_MARKER = "[$APP_MARKER] "

    /** Awalan nama berkas paket log BARU (Batch 134): `Vidsize_logcat_<ts>_<uuid>.txt`. */
    const val FILE_PREFIX = "${APP_MARKER}_logcat"

    /** Awalan nama berkas lama (Batch 106-133, tanpa penanda proyek); tetap dikenali supaya berkas lama muncul di riwayat. */
    private const val LEGACY_FILE_PREFIX = "logcat"

    /** Folder yang sama dengan `CrashLogger` (konstanta dikembarkan: berkas ini sengaja mandiri). */
    private const val RELATIVE_DIR = "Documents/VideoResizer/logs/"
    private const val SHARE_DIR = "logcat"
    private const val SHARE_KEEP = 4

    /** True bila [name] = berkas paket log app ini (nama baru berpenanda proyek atau nama lama Batch 106-133). */
    fun isLogFile(name: String): Boolean = name.startsWith("${FILE_PREFIX}_") || name.startsWith("${LEGACY_FILE_PREFIX}_")

    /** Bagian yang barisnya berasal dari `logcat`: tiap barisnya diberi [LINE_MARKER] (keluaran `dumpsys` tetap mentah apa adanya). */
    private fun isLogcatSection(section: LogSection): Boolean =
        section == LogSection.APP_LOG || section == LogSection.ALL_BUFFERS

    // ------------------------------------------------------------------ perintah

    fun collectCommand(section: LogSection, packageName: String): List<String> = when (section) {
        LogSection.APP_LOG -> listOf("logcat", "-v", "threadtime", "-d", "--pid=${AndroidProcess.myPid()}")
        LogSection.ALL_BUFFERS -> listOf("logcat", "-v", "threadtime", "-d", "-b", "all", "--uid=${AndroidProcess.myUid()}")
        LogSection.GFXINFO -> listOf("dumpsys", "gfxinfo", packageName, "framestats")
        LogSection.MEMINFO -> listOf("dumpsys", "meminfo", packageName)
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
     * Mengumpulkan SATU paket lengkap lalu menyimpannya sebagai satu berkas baru di riwayat. Izin Shizuku diberikan = semua buffer
     * (sudah memuat log proses ini) + gfxinfo + meminfo; belum = log proses ini saja. Bagian yang gagal tak menggagalkan paket: galat
     * mentahnya ditulis di bagian itu; bila semua bagian gagal, melempar [IOException] (tanpa berkas). Bila "semua buffer" gagal,
     * log proses ini ditambahkan sebagai cadangan. Memblokir: panggil dari Dispatchers.IO. Pemangkasan riwayat best-effort.
     */
    fun collect(context: Context): CollectResult {
        val packageName = context.packageName
        val plan = if (shizukuStatus() == ShizukuStatus.GRANTED) {
            listOf(LogSection.ALL_BUFFERS, LogSection.GFXINFO, LogSection.MEMINFO)
        } else {
            listOf(LogSection.APP_LOG)
        }
        val results = ArrayList<SectionResult>()
        for (section in plan) results.add(readSection(section, packageName))
        val first = results.first()
        if (first.section == LogSection.ALL_BUFFERS && first.error != null) results.add(readSection(LogSection.APP_LOG, packageName))
        if (results.all { it.error != null }) {
            throw IOException(results.first().error?.message ?: "Tidak ada bagian log yang berhasil dikumpulkan", results.first().error)
        }
        writeLog(context, results)
        runCatching { trimHistory(context) }.onFailure { Log.e(TAG, "trimHistory", it) }
        return CollectResult(lines = results.sumOf { it.lines.size }, failedSections = results.count { it.error != null })
    }

    /**
     * Menjalankan satu bagian; [Exception] dicatat di hasil (bukan dilempar) supaya bagian lain tetap terkumpul. Catch generik
     * DISENGAJA: refleksi + proses Shizuku bisa melempar beragam tipe (IOException, SecurityException, IllegalStateException,
     * RemoteException, ReflectiveOperationException) dan satu bagian gagal tak boleh menjatuhkan aplikasi. [Error] tetap dilempar.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun readSection(section: LogSection, packageName: String): SectionResult = try {
        SectionResult(section, readTail(section, packageName), null)
    } catch (e: Exception) {
        Log.e(TAG, "readSection ${section.name}", e)
        SectionResult(section, emptyList(), e)
    }

    /** Membaca keluaran perintah sampai habis; hanya [MAX_LINES] baris terakhir yang disimpan di memori. */
    private fun readTail(section: LogSection, packageName: String): List<String> {
        val cmd = collectCommand(section, packageName)
        val process = if (section.viaShizuku) startShizuku(cmd) else startPlain(cmd)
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

    /**
     * Menulis [results] (header + satu penanda per bagian) ke `Vidsize_logcat_<ts>_<uuid>.txt` lewat MediaStore, ditulis berpenyangga; berkas
     * gagal = dihapus. Bagian gagal ditulis sebagai stacktrace mentah tanpa penjelasan buatan.
     */
    private fun writeLog(context: Context, results: List<SectionResult>) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(FileColumns.DISPLAY_NAME, "${FILE_PREFIX}_${stamp}_${UUID.randomUUID()}.txt")
            put(FileColumns.MIME_TYPE, "text/plain")
            put(FileColumns.RELATIVE_PATH, RELATIVE_DIR)
        }
        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
            ?: throw IOException("MediaStore menolak membuat berkas")
        var complete = false
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Gagal membuka berkas keluaran")
            out.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(headerFor(context, results))
                for (result in results) {
                    writer.write("===== $APP_MARKER: ${result.section.title} =====")
                    writer.newLine()
                    val marked = isLogcatSection(result.section)
                    val failure = result.error
                    // Stacktrace bagian gagal ikut diberi penanda per baris (isi tetap mentah), supaya klaim header berlaku untuk SEMUA baris.
                    val rawLines = if (failure != null) {
                        Log.getStackTraceString(failure).trimEnd().lines() + result.lines
                    } else {
                        result.lines
                    }
                    for (line in rawLines) {
                        if (marked) writer.write(LINE_MARKER)
                        writer.write(line)
                        writer.newLine()
                    }
                    writer.newLine()
                }
            }
            complete = true
        } finally {
            if (!complete) resolver.delete(uri, null, null)
        }
    }

    private fun headerFor(context: Context, results: List<SectionResult>): String {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        return buildString {
            appendLine("=== Vidsize Paket log ===")
            appendLine("Aplikasi: $APP_MARKER (${context.packageName})")
            appendLine("Marker: setiap baris bagian logcat diawali \"${LINE_MARKER.trim()}\"")
            appendLine("Timestamp: ${Date()}")
            appendLine("App version: ${info?.versionName}")
            appendLine("OS: Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            appendLine("Device model: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            appendLine("Bagian: " + results.joinToString(", ") { "${it.section.name}=${if (it.error == null) "OK" else "GAGAL"}" })
            appendLine()
        }
    }

    // ------------------------------------------------------------------ riwayat

    /**
     * Riwayat = berkas `Vidsize_logcat_*` (paket log) + `logcat_*` (nama lama sebelum Batch 134) + `dump_*` (lama, Batch 106/107)
     * milik app ini di folder log, terbaru dulu. Melempar bila MediaStore menolak kueri.
     */
    fun listHistory(context: Context): List<LogEntry> {
        val projection = arrayOf(FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.SIZE, FileColumns.DATE_ADDED)
        val selection = "${FileColumns.RELATIVE_PATH} = ? AND " +
            "(${FileColumns.DISPLAY_NAME} LIKE ? OR ${FileColumns.DISPLAY_NAME} LIKE ? OR ${FileColumns.DISPLAY_NAME} LIKE ?)"
        val args = arrayOf(RELATIVE_DIR, "${FILE_PREFIX}_%.txt", "${LEGACY_FILE_PREFIX}_%.txt", "dump_%.txt")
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
