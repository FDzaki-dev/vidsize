package com.example.videoresizer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process as AndroidProcess
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import rikka.shizuku.Shizuku

/**
 * Batch 106: sumber data tab Logcat Aplikasi — berkas mesin (non-UI) yang mandiri. Dua jalur:
 *  - biasa: `logcat --pid=<pid>` dijalankan app sendiri (Android hanya memberi log milik app itu sendiri; tanpa izin khusus);
 *  - Shizuku: perintah yang sama dijalankan sebagai `shell` (uid 2000) sehingga bisa membaca semua buffer + `--uid` (termasuk
 *    proses sebelumnya) dan memanggil `dumpsys` (gfxinfo/meminfo) — butuh izin Shizuku yang diberikan pengguna.
 * Semua keluaran dibaca baris demi baris (tanpa memuat seluruh byte ke memori); penampil membatasi jumlah baris.
 */

/** Satu baris log: [seq] nomor urut mutlak (kunci daftar), [level] huruf V/D/I/W/E/F bila format `threadtime` cocok, selain itu null. */
class LogLine(val seq: Long, val text: String, val level: Char?)

/** Status Shizuku untuk UI. */
enum class ShizukuStatus { NOT_RUNNING, UNSUPPORTED, NO_PERMISSION, GRANTED }

/** Jenis dump yang hanya bisa lewat Shizuku. */
enum class DumpKind(val label: String, val filePrefix: String) {
    LOGCAT_ALL("Logcat penuh", "dump_logcat"),
    GFXINFO("gfxinfo (GPU/jank)", "dump_gfxinfo"),
    MEMINFO("meminfo", "dump_meminfo")
}

object LogcatSource {

    /** Batas baris yang disimpan di memori penampil. */
    const val MAX_LINES = 4000

    private val THREADTIME = Regex("""^\d\d-\d\d \d\d:\d\d:\d\d\.\d{3}\s+\d+\s+\d+\s+([VDIWEF])\s""")

    fun parse(seq: Long, raw: String): LogLine = LogLine(seq, raw, THREADTIME.find(raw)?.groupValues?.get(1)?.get(0))

    /** Urutan keparahan untuk filter level minimum. */
    fun severity(level: Char?): Int = when (level) {
        'V' -> 0
        'D' -> 1
        'I' -> 2
        'W' -> 3
        'E' -> 4
        'F' -> 5
        else -> -1
    }

    // ------------------------------------------------------------------ perintah

    /** `logcat` app sendiri. [viaShizuku] = semua buffer + semua proses app (`--uid`); [follow] = tanpa `-d` (terus mengalir). */
    fun logcatCommand(viaShizuku: Boolean, follow: Boolean): List<String> {
        val cmd = mutableListOf("logcat", "-v", "threadtime")
        if (!follow) cmd.add("-d")
        if (viaShizuku) {
            cmd.add("-b")
            cmd.add("all")
            cmd.add("--uid=${AndroidProcess.myUid()}")
        } else {
            cmd.add("--pid=${AndroidProcess.myPid()}")
        }
        return cmd
    }

    fun dumpCommand(kind: DumpKind, packageName: String): List<String> = when (kind) {
        DumpKind.LOGCAT_ALL -> logcatCommand(viaShizuku = true, follow = false)
        DumpKind.GFXINFO -> listOf("dumpsys", "gfxinfo", packageName, "framestats")
        DumpKind.MEMINFO -> listOf("dumpsys", "meminfo", packageName)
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

    // ------------------------------------------------------------------ simpan / bagikan

    fun headerFor(context: Context, title: String): String {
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

    /** Menulis [text] ke cache untuk dibagikan lewat FileProvider (path `cache` di file_paths.xml); null bila gagal. */
    fun writeShareFile(context: Context, prefix: String, text: String): File? = runCatching {
        val dir = File(context.cacheDir, "logcat").apply { mkdirs() }
        dir.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() }?.dropLast(4)?.forEach { it.delete() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        File(dir, "${prefix}_$stamp.txt").also { f -> f.bufferedWriter(Charsets.UTF_8).use { it.write(text) } }
    }.getOrNull()
}
