package com.example.videoresizer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Batch 139: pemasangan diri sendiri lewat [PackageInstaller] tanpa dialog (Android 12+,
 * `USER_ACTION_NOT_REQUIRED` + izin `UPDATE_PACKAGES_WITHOUT_USER_ACTION`). Sistem tetap berhak meminta konfirmasi
 * (izin "sumber tak dikenal" belum diberikan, Play Protect, kebijakan OEM): dialog itu hanya dibuka bila pemasangan
 * dimulai pengguna; pemasangan otomatis membatalkan sesinya. Pemasangan yang berhasil MENUTUP proses app.
 * Tanda tangan APK diverifikasi sistem.
 */
object SilentInstaller {

    private const val EXTRA_USER_INITIATED = "user_initiated"
    private const val TAG = "SilentInstaller"

    // Utas latar tingkat-proses: penulisan sesi tak boleh batal hanya karena Activity dihentikan. Sengaja executor,
    // bukan korutin (run #79: lambda suspend memicu temuan SpotBugs pada kode sintetis).
    private val worker = Executors.newSingleThreadExecutor()
    private val busy = AtomicBoolean(false)
    private val failureState = MutableStateFlow<String?>(null)

    /** Pesan kegagalan sesi terakhir; null bila belum ada/sedang dicoba lagi. */
    val failure: StateFlow<String?> = failureState.asStateFlow()

    /** true setelah [install] pernah dipanggil di proses ini: pemasangan otomatis tak boleh menimpa/mengulang sesi itu. */
    private val attempted = AtomicBoolean(false)
    fun hasAttempted(): Boolean = attempted.get()

    /** Aman dipanggil berulang: panggilan saat sesi sebelumnya masih ditulis diabaikan. */
    fun install(context: Context, apk: File, userInitiated: Boolean) {
        if (!busy.compareAndSet(false, true)) return
        attempted.set(true)
        failureState.value = null
        val app = context.applicationContext
        worker.execute { runSession(app, apk, userInitiated) }
    }

    private fun runSession(context: Context, apk: File, userInitiated: Boolean) {
        try {
            CrashLogger.nonFatal<Unit>(
                onFailure = { e ->
                    CrashLogger.logCaught(context, TAG, e)
                    failureState.value = e.message ?: "Gagal memasang update"
                }
            ) { commit(context, apk, userInitiated) }
        } finally {
            busy.set(false)
        }
    }

    private fun commit(context: Context, apk: File, userInitiated: Boolean) {
        val installer = context.packageManager.packageInstaller
        // Sisa sesi milik app ini (proses mati di tengah jalan) dibuang dulu.
        installer.mySessions.forEach { old ->
            runCatching { installer.abandonSession(old.sessionId) }
                .onFailure { CrashLogger.logCaught(context, TAG, it) }
        }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        var committed = false
        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val status = Intent(context, InstallStatusReceiver::class.java)
                    .putExtra(EXTRA_USER_INITIATED, userInitiated)
                // FLAG_MUTABLE wajib: sistem mengisi extra status. Intent eksplisit -> aman.
                val pending = PendingIntent.getBroadcast(
                    context, sessionId, status,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
                committed = true
            }
        } finally {
            if (!committed) {
                runCatching { installer.abandonSession(sessionId) }
                    .onFailure { CrashLogger.logCaught(context, TAG, it) }
            }
        }
    }

    internal fun onStatus(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> onPendingUserAction(context, intent)
            // Pengguna sendiri membatalkan: bukan kegagalan.
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                CrashLogger.logCaught(context, TAG, IllegalStateException("status=$status $message"))
                failureState.value = "Pemasangan gagal (kode $status). $message".trim()
            }
        }
    }

    private fun onPendingUserAction(context: Context, intent: Intent) {
        if (!intent.getBooleanExtra(EXTRA_USER_INITIATED, false)) {
            val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
            runCatching { context.packageManager.packageInstaller.abandonSession(sessionId) }
                .onFailure { CrashLogger.logCaught(context, TAG, it) }
            failureState.value = "Sistem meminta konfirmasi. Ketuk Pasang sekarang."
            return
        }
        @Suppress("DEPRECATION")
        val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        CrashLogger.nonFatal<Unit>(
            onFailure = { e ->
                CrashLogger.logCaught(context, TAG, e)
                failureState.value = e.message ?: "Gagal membuka konfirmasi pemasangan"
            }
        ) {
            checkNotNull(confirm) { "Intent konfirmasi kosong" }
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Penerima status sesi [SilentInstaller] (tidak diekspor). */
class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SilentInstaller.onStatus(context, intent)
    }
}
