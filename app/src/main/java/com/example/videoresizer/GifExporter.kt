package com.example.videoresizer

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

sealed class GifExportResult {
    /**
     * [width]/[height]/[sizeBytes] = hasil nyata. Batch 117: resolusi dan kualitas SELALU persis pilihan user (tak pernah diturunkan
     * otomatis); ukuran di atas [GifExporter.SIZE_WARNING_BYTES] hanya ditandai [exceedsSizeWarning] agar UI menampilkan peringatan.
     */
    data class Success(
        val outputFile: File,
        val frameCount: Int,
        val width: Int = 0,
        val height: Int = 0,
        val sizeBytes: Long = 0L,
        /** Mode Target ukuran (Batch 121): persen Kompres yang akhirnya dipakai (100 = tanpa kompres); null = mode manual. */
        val compressPercentUsed: Int? = null,
        /** Mode Target ukuran: true bila ukuran akhir <= target; null = mode manual. */
        val targetReached: Boolean? = null,
        /** Mode Target ukuran: catatan tiap percobaan (`70% -> 20.4 MB; 47% -> 13.6 MB`) untuk kartu hasil/diagnosis; null = mode manual. */
        val passLog: String? = null
    ) : GifExportResult() {
        val exceedsSizeWarning: Boolean get() = sizeBytes > GifExporter.SIZE_WARNING_BYTES
    }

    data class Failure(val reason: String) : GifExportResult()
}

/**
 * Mengubah rentang video menjadi GIF animasi. Seluruh alur STREAMING (beberapa frame di memori pada satu waktu), sehingga
 * 30 fps / 500+ px tidak memuat ratusan bitmap sekaligus.
 *
 * Alur: (1) ambil beberapa frame sampel merata sepanjang klip -> palet global median-cut ([GifColorHistogram]); (2) frame
 * diambil SEKUENSIAL lewat [VideoFrameDecoder] (MediaCodec; Batch 115) pada thread terpisah, sementara thread pemanggil memetakannya
 * ke palet dgn dithering ordered + kuantisasi paralel antar-baris dan mengodekan delta terhadap frame sebelumnya
 * ([GifFrameQuantizer]: hanya area berubah ditulis, sisanya transparan) langsung ke berkas ([GifStreamWriter]); (3)
 * kualitas (toleransi delta, palet, dithering) dan resolusi memakai persis pilihan user dari awal sampai akhir (Batch 117: tak ada
 * penyesuaian otomatis, tak ada pengecilan resolusi). Ukuran di atas [SIZE_WARNING_BYTES] (13 MB) hanya diberi peringatan oleh UI.
 *
 * Geometri (Batch 116, "1:1 Stretch" = rasio 1:1): keluaran PERSEGI lebar x lebar; SELURUH frame sumber (rotasi diperhitungkan)
 * diregangkan (stretch) ke persegi itu, tanpa crop dan tanpa pita (meniru aplikasi pembanding: Resolusi "453x453"). Parameter
 * `squareStretch = false` mempertahankan perilaku Batch 115 (rasio tampil sumber, tinggi = [outputHeightFor]).
 *
 * Jalur cepat dijaga: frame decode sekuensial pertama dibandingkan dgn frame `MediaMetadataRetriever` pada waktu yang sama
 * ([FrameCompare]); bila beda jauh, tak didukung, atau decoder gagal di tengah jalan, sisa frame diambil lewat jalur lama.
 *
 * Panggil dari dispatcher latar (mis. Dispatchers.Default): proses sinkron dan memblokir sampai selesai.
 */
object GifExporter {

    /**
     * Batas atas jumlah frame (30 fps x 15 dtk): pagar pengaman waktu proses; UI memperkirakan jumlah frame lebih dulu dan
     * menonaktifkan tombol sebelum mencapainya.
     */
    const val MAX_FRAMES = 450

    /**
     * Ambang PERINGATAN ukuran berkas GIF (13 MB desimal). Bukan batas: hasil di atas ambang tetap dikembalikan apa adanya
     * ([GifExportResult.Success.exceedsSizeWarning]); kualitas/resolusi tak pernah diturunkan otomatis (Batch 117).
     */
    const val SIZE_WARNING_BYTES = 13_000_000L

    /** Lebar terkecil yang ditawarkan slider Resolusi. */
    const val MIN_WIDTH = 160

    /** Lebar terbesar yang ditawarkan slider Resolusi. */
    const val MAX_UI_WIDTH = 1080

    private const val WRITE_BUFFER_BYTES = 64 * 1024
    private const val PALETTE_SAMPLE_FRAMES = 10
    private const val PALETTE_SAMPLE_PIXELS = 60_000
    private const val PALETTE_PROGRESS_PERCENT = 10

    private const val MIN_DELAY_CS = 2
    private const val PERCENT_FULL = 100

    /** Pipeline: frame yang boleh mengantre / buffer total (antre + 1 diproses konsumen + 1 diisi produsen). */
    private const val QUEUE_CAPACITY = 2
    private const val POOL_SIZE = 4
    private const val POLL_MS = 100L
    private const val JOIN_TIMEOUT_MS = 5_000L
    private const val MAX_WORKERS = 4

    /** Ambang selisih rata-rata blok (skala 0..255) untuk menerima frame decode sekuensial terhadap referensi retriever. */
    private const val GATE_MAX_DIFFERENCE = 14.0

    /** Hasil satu percobaan encoding pada satu lebar. */
    private sealed class Attempt {
        class Done(val width: Int, val height: Int, val frames: Int, val bytes: Long) : Attempt()
        object Cancelled : Attempt()
        object NoFrames : Attempt()
    }

    /** Ukuran bingkai keluaran + permintaan `getScaledFrameAtTime` (null = jalur decode penuh + skala manual). */
    private class FrameGeometry(val width: Int, val height: Int, val request: ScaledRequest?)

    private class ScaledRequest(val requestWidth: Int, val requestHeight: Int)

    /** Ukuran tampil sumber (rotasi diperhitungkan) + rotasi searah jarum jam yang menegakkannya. */
    private class DisplayInfo(val width: Int, val height: Int, val rotation: Int)

    /** Konteks satu ekspor; [codecUsable] dimatikan bila jalur cepat ditolak/gagal dan tak dicoba lagi pada percobaan berikutnya. */
    private class Session(
        val context: Context,
        val sourceUri: Uri,
        val retriever: MediaMetadataRetriever,
        val params: MediaMetadataRetriever.BitmapParams,
        val display: DisplayInfo?,
        val startUs: Long,
        val clipMs: Long,
        val frameCount: Int,
        val intervalMs: Double,
        val outputFile: File,
        val onProgress: (Int) -> Unit,
        val isCancelled: () -> Boolean,
        val square: Boolean
    ) {
        @Volatile
        var codecUsable: Boolean = display != null

        /**
         * Histogram warna hasil pass sampel, dipakai ulang antar percobaan mode Target ukuran (Batch 124): geometri sama => histogram sama;
         * hanya ukuran palet yang berbeda, dan [GifColorHistogram.buildPalette] tidak mengubah histogram. Menghemat satu pass decode
         * per percobaan tambahan.
         */
        @Volatile
        var histogramCache: GifColorHistogram? = null

        /** Sesi yang sama untuk satu percobaan lain (mode Target ukuran): berkas keluaran dan pelaporan progres sendiri. */
        fun forPass(file: File, progress: (Int) -> Unit): Session {
            val pass = Session(
                context, sourceUri, retriever, params, display, startUs, clipMs, frameCount, intervalMs, file, progress, isCancelled, square
            )
            pass.codecUsable = codecUsable
            pass.histogramCache = histogramCache
            return pass
        }
    }

    private enum class PassEnd { COMPLETED, ABORTED, REJECTED }

    /** Satu frame di antrean produsen -> konsumen. [pixels] null: [repeat] = sama dgn sebelumnya, selain itu hilang. */
    private class FrameItem(val index: Int, val pixels: IntArray?, val repeat: Boolean)

    /**
     * Batch 116: tinggi keluaran untuk lebar [width]; [square] = "1:1 Stretch" (tinggi = lebar), selain itu rasio tampil sumber
     * ([outputHeightFor] tiga argumen). Dipakai UI (label Resolusi) dan encoder.
     */
    fun outputHeightFor(width: Int, displayWidth: Int, displayHeight: Int, square: Boolean): Int =
        if (square) width.coerceAtLeast(1) else outputHeightFor(width, displayWidth, displayHeight)

    /** Tinggi keluaran untuk lebar [width] pada rasio tampil sumber (dibulatkan, minimal 1). */
    fun outputHeightFor(width: Int, displayWidth: Int, displayHeight: Int): Int {
        if (displayWidth <= 0 || displayHeight <= 0) return width.coerceAtLeast(1)
        return ((displayHeight.toLong() * width + displayWidth / 2) / displayWidth).toInt().coerceAtLeast(1)
    }

    /**
     * @param quality preset kualitas ([GifQuality]).
     * @param compressPercent null = Kompres mati; 10..100 = persen kualitas kompresi lossy ([GifQualityProfile.of]; 70 memangkas
     *        ~50% ukuran dgn kualitas terlihat terjaga pada klip uji, Batch 119; 100 = tanpa kompres tambahan). Resolusi dan FPS tak pernah disentuh.
     * @param targetBytes mode Target ukuran (Batch 121): bukan null = persen Kompres DICARI otomatis ([GifSizeTargetSearch], maks
     *        [GifSizeTargetSearch.MAX_PASSES] encoding penuh) agar hasil <= target; [compressPercent] diabaikan. Resolusi dan FPS tak disentuh.
     * @param shrinkToTarget hanya berlaku bersama [targetBytes] (Batch 125): true = bila kompres wajar tak cukup, resolusi dikecilkan
     *        ([GifTargetPlan], sampai 60% lebar) agar target tercapai; false = resolusi tak pernah disentuh.
     * @param squareStretch true (bawaan, Batch 116) = keluaran persegi lebar x lebar dgn frame diregangkan; false = rasio tampil sumber.
     */
    fun export(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        fps: Int,
        targetWidth: Int,
        outputFile: File,
        onProgress: (Int) -> Unit,
        isCancelled: () -> Boolean = { false },
        quality: GifQuality = GifQuality.TINGGI,
        compressPercent: Int? = null,
        squareStretch: Boolean = true,
        targetBytes: Long? = null,
        shrinkToTarget: Boolean = false
    ): GifExportResult {
        if (endMs <= startMs || fps <= 0 || targetWidth <= 0) {
            return GifExportResult.Failure("Rentang waktu atau pengaturan tidak valid.")
        }
        val clipMs = endMs - startMs
        val frameCount = (clipMs * fps / 1000.0).toInt().coerceIn(1, MAX_FRAMES)
        // Jarak waktu NYATA antar frame: sama dgn 1000/fps kecuali MAX_FRAMES memotong jumlah frame.
        val intervalMs = clipMs.toDouble() / frameCount

        val retriever = MediaMetadataRetriever()
        try {
            return CrashLogger.nonFatal<GifExportResult>(
                onFailure = { e ->
                    CrashLogger.logCaught(context, "GifExporter.export", e)
                    runCatching { outputFile.delete() }
                    GifExportResult.Failure(e.message ?: "Gagal membuat GIF")
                }
            ) {
                retriever.setDataSource(context, sourceUri)
                val display = readDisplayInfo(retriever)
                val session = Session(
                    context, sourceUri, retriever,
                    MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 },
                    display, startMs * 1000, clipMs, frameCount, intervalMs, outputFile, onProgress, isCancelled, squareStretch
                )
                // Jangan memperbesar melebihi sisi terpanjang sumber (persegi) / lebar sumber: hanya menambah ukuran tanpa detail.
                val widthCap = when {
                    display == null -> targetWidth
                    squareStretch -> max(display.width, display.height)
                    else -> display.width
                }
                val width = min(targetWidth, widthCap)
                val profile = GifQualityProfile.of(quality, compressPercent)
                if (targetBytes != null) {
                    exportToTarget(session, width, quality, targetBytes, shrinkToTarget)
                } else when (val outcome = encodeOnce(session, width, profile)) {
                    is Attempt.Cancelled -> {
                        runCatching { outputFile.delete() }
                        GifExportResult.Failure("Dibatalkan.")
                    }
                    is Attempt.NoFrames -> {
                        runCatching { outputFile.delete() }
                        GifExportResult.Failure("Tidak ada frame yang berhasil diambil dari video ini.")
                    }
                    is Attempt.Done -> {
                        onProgress(100)
                        GifExportResult.Success(outputFile, outcome.frames, outcome.width, outcome.height, outcome.bytes)
                    }
                }
            }
        } finally {
            retriever.release()
        }
    }

    /**
     * Mode Target ukuran (Batch 121): encode berulang (maks [GifSizeTargetSearch.MAX_PASSES]) dgn persen Kompres hasil
     * [GifSizeTargetSearch]; berkas terbaik sementara disimpan di [Session.outputFile], percobaan lain ke berkas `.try` sementara.
     */
    private fun exportToTarget(session: Session, width: Int, quality: GifQuality, targetBytes: Long, shrink: Boolean): GifExportResult {
        val outputFile = session.outputFile
        val tryFile = File(outputFile.parentFile, outputFile.name + ".try")
        val search = GifSizeTargetSearch(targetBytes)
        var bestAttempt: Attempt.Done? = null
        var failure: String? = null
        try {
            while (failure == null) {
                val percent = search.nextPercent() ?: break
                val passIndex = search.passes
                val pass = session.forPass(tryFile) { p ->
                    session.onProgress(((passIndex * PERCENT_FULL + p) / GifSizeTargetSearch.MAX_PASSES).coerceIn(0, PERCENT_FULL - 1))
                }
                val plan = GifTargetPlan.of(percent, shrink)
                val passWidth = ((width * plan.widthScale).roundToInt() / 2 * 2).coerceIn(MIN_WIDTH, maxOf(width, MIN_WIDTH))
                val attempt = encodeOnce(pass, passWidth, GifQualityProfile.ofExact(quality, plan.compressPercent))
                session.codecUsable = pass.codecUsable
                session.histogramCache = pass.histogramCache
                when (attempt) {
                    is Attempt.Cancelled -> failure = "Dibatalkan."
                    is Attempt.NoFrames -> failure = "Tidak ada frame yang berhasil diambil dari video ini."
                    is Attempt.Done -> {
                        val probe = search.record(percent, attempt.bytes)
                        if (search.best() === probe) {
                            promote(tryFile, outputFile)
                            bestAttempt = attempt
                        }
                    }
                }
            }
        } finally {
            runCatching { tryFile.delete() }
        }
        val done = bestAttempt
        val chosen = search.best()
        if (failure != null || done == null || chosen == null) {
            runCatching { outputFile.delete() }
            return GifExportResult.Failure(failure ?: "Gagal membuat GIF")
        }
        session.onProgress(PERCENT_FULL)
        return GifExportResult.Success(
            outputFile, done.frames, done.width, done.height, done.bytes,
            compressPercentUsed = Math.round(GifTargetPlan.of(chosen.percent, shrink).compressPercent).toInt(), targetReached = search.reached, passLog = search.summary()
        )
    }

    /** Menjadikan [source] sebagai [target] (menimpa); rename dulu, bila gagal salin lalu hapus. */
    private fun promote(source: File, target: File) {
        runCatching { target.delete() }
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            runCatching { source.delete() }
        }
    }

    /**
     * Satu percobaan penuh pada lebar [width]: palet sampel, lalu frame demi frame ke berkas keluaran.
     * Produsen (decode + konversi/skala) berjalan di thread sendiri; konsumen (kuantisasi + LZW + tulis) di thread pemanggil.
     */
    @Suppress("TooGenericExceptionCaught") // thread produsen harus meneruskan APA PUN kegagalannya ke konsumen (dilempar ulang di sana)
    private fun encodeOnce(session: Session, width: Int, profile: GifQualityProfile): Attempt {
        val geometry = resolveGeometry(session, width) ?: return Attempt.NoFrames
        val w = geometry.width
        val h = geometry.height
        val frameCount = session.frameCount

        // (1) Palet global dari frame sampel yang tersebar merata (satu pass decode sekuensial; sampel pertama jadi gerbang jalur cepat).
        val cached = session.histogramCache
        val histogram = if (cached != null) {
            cached
        } else {
            val sample = samplePalette(session, geometry)
            if (sample.cancelled) return Attempt.Cancelled
            val sampled = sample.histogram ?: return Attempt.NoFrames
            session.histogramCache = sampled
            sampled
        }
        val quantizer = GifFrameQuantizer(histogram.buildPalette(profile.paletteColors), w, h)
        val tolerance = profile.toleranceWeighted // TETAP sepanjang encoding (pilihan user)
        val relaxed = profile.relaxed // toleransi mengikuti tekstur + penahanan perubahan terisolasi (Kompres, Batch 119)
        val lossy = profile.lossyWeighted // LZW lossy (Kompres, Batch 119); 0 = mati
        val blank = ByteArray(1) { quantizer.transparentIndex.toByte() }

        // (2) Produsen: decode/konversi frame -> antrean. Konsumen: kuantisasi delta -> berkas.
        val queue = ArrayBlockingQueue<FrameItem>(QUEUE_CAPACITY)
        val pool = ArrayBlockingQueue<IntArray>(POOL_SIZE)
        repeat(POOL_SIZE) { pool.add(IntArray(w * h)) }
        val abort = AtomicBoolean(false)
        val producerDone = AtomicBoolean(false)
        val producerError = AtomicReference<Throwable?>(null)
        val targets = LongArray(frameCount) { session.startUs + (it * session.intervalMs * 1000.0).roundToLong() }
        val provider: () -> IntArray? = {
            var buffer: IntArray? = null
            while (buffer == null && !abort.get()) buffer = pool.poll(POLL_MS, TimeUnit.MILLISECONDS)
            buffer
        }
        val producerSink = DecodedFrameSink { index, pixels, repeat ->
            val item = FrameItem(index, pixels, repeat)
            var queued = false
            while (!queued && !abort.get()) queued = queue.offer(item, POLL_MS, TimeUnit.MILLISECONDS)
            queued
        }
        val producer = Thread({
            try {
                runPass(session, geometry, targets, { abort.get() || session.isCancelled() }, provider, producerSink, null)
            } catch (t: Throwable) {
                producerError.set(t)
            } finally {
                producerDone.set(true)
            }
        }, "gif-frames")
        producer.isDaemon = true

        val workers = min(MAX_WORKERS, Runtime.getRuntime().availableProcessors())
        val executor: ExecutorService? = if (workers > 1) Executors.newFixedThreadPool(workers) else null
        var fetched = 0
        var written = 0
        var aborted: Attempt? = null
        try {
            producer.start()
            FileOutputStream(session.outputFile).buffered(WRITE_BUFFER_BYTES).use { out ->
                val writer = GifStreamWriter(out, w, h, quantizer.writerPalette)
                var exhausted = false
                for (i in 0 until frameCount) {
                    if (session.isCancelled()) {
                        aborted = Attempt.Cancelled
                        break
                    }
                    val delay = max(MIN_DELAY_CS, delayCentiseconds(i + 1, session.intervalMs) - delayCentiseconds(i, session.intervalMs))
                    var item: FrameItem? = null
                    if (!exhausted) {
                        item = awaitItem(queue, producerDone, session.isCancelled)
                        if (item == null) exhausted = true
                    }
                    var changed = false
                    val pixels = item?.pixels
                    if (pixels != null) {
                        fetched++
                        changed = quantizer.quantizeParallel(pixels, tolerance, profile.dither, executor, workers, relaxed)
                        // Kolam berkapasitas POOL_SIZE = jumlah buffer yang beredar, jadi offer tak pernah menolak; invarian diperiksa
                        // (hasil offer tak boleh diabaikan: SpotBugs RV_RETURN_VALUE_IGNORED_BAD_PRACTICE run #58).
                        check(pool.offer(pixels)) { "kolam buffer penuh (invarian kapasitas terlanggar)" }
                    } else if (item != null && item.repeat) {
                        fetched++ // frame sumber sama dgn sebelumnya: valid, tak berubah
                    }
                    if (changed) {
                        quantizer.writeRegion(writer, delay, lossy)
                    } else {
                        // Frame tak berubah / gagal diambil: satu piksel transparan menjaga jeda waktu tetap benar.
                        writer.writeFrame(blank, 0, 0, 1, 1, delay, quantizer.transparentIndex)
                    }
                    written++
                    session.onProgress(PALETTE_PROGRESS_PERCENT + ((i + 1) * (100 - PALETTE_PROGRESS_PERCENT)) / frameCount)
                }
                if (aborted == null) {
                    val failure = producerError.get()
                    if (failure != null) throw failure
                    writer.finish()
                }
            }
        } finally {
            abort.set(true)
            if (producer.isAlive) producer.join(JOIN_TIMEOUT_MS)
            executor?.shutdownNow()
        }
        val abortedResult = aborted
        if (abortedResult != null) {
            runCatching { session.outputFile.delete() }
            return abortedResult
        }
        if (fetched == 0) return Attempt.NoFrames
        return Attempt.Done(w, h, written, session.outputFile.length())
    }

    /** Hasil pass sampel palet: [histogram] null = tak ada frame yang berhasil diambil. */
    private class PaletteSample(val histogram: GifColorHistogram?, val cancelled: Boolean)

    /** Pass sampel: [PALETTE_SAMPLE_FRAMES] frame merata sepanjang klip -> histogram warna. Frame pertama menguji gerbang jalur cepat. */
    private fun samplePalette(session: Session, geometry: FrameGeometry): PaletteSample {
        val w = geometry.width
        val h = geometry.height
        val sampleCount = min(session.frameCount, PALETTE_SAMPLE_FRAMES)
        val sampleTargets = LongArray(sampleCount) {
            session.startUs + ((it + 0.5) * session.clipMs * 1000.0 / sampleCount).roundToLong()
        }
        val stride = max(1, (w * h) / PALETTE_SAMPLE_PIXELS) or 1
        val sampleBuffer = IntArray(w * h)
        while (true) {
            val histogram = GifColorHistogram()
            var sampledNow = 0
            val sampleSink = DecodedFrameSink { index, pixels, _ ->
                if (pixels != null) {
                    histogram.add(pixels, w * h, stride)
                    sampledNow++
                }
                session.onProgress(((index + 1) * PALETTE_PROGRESS_PERCENT) / sampleCount)
                true
            }
            val end = runPass(session, geometry, sampleTargets, session.isCancelled, { sampleBuffer }, sampleSink) { index, pixels ->
                matchesReference(session, geometry, sampleTargets[index], pixels)
            }
            when (end) {
                PassEnd.ABORTED -> return PaletteSample(null, true)
                PassEnd.REJECTED -> continue // jalur cepat ditolak gerbang: ulangi pass sampel lewat jalur lama
                PassEnd.COMPLETED -> return PaletteSample(if (sampledNow > 0) histogram else null, false)
            }
        }
    }

    /** Menunggu frame berikutnya dari produsen; null bila produsen selesai tanpa sisa atau dibatalkan. */
    private fun awaitItem(queue: ArrayBlockingQueue<FrameItem>, producerDone: AtomicBoolean, isCancelled: () -> Boolean): FrameItem? {
        while (true) {
            val item = queue.poll(POLL_MS, TimeUnit.MILLISECONDS)
            if (item != null) return item
            if (producerDone.get()) return queue.poll()
            if (isCancelled()) return null
        }
    }

    /**
     * Menjalankan satu pass pengambilan frame untuk [targetsUs]: lewat [VideoFrameDecoder] bila [Session.codecUsable], lalu (atau bila
     * tak didukung / gagal di tengah jalan) lewat `MediaMetadataRetriever` untuk sisa target. [gate] (opsional) menguji frame decode
     * sekuensial PERTAMA; false -> jalur cepat dimatikan dan pass dikembalikan sebagai [PassEnd.REJECTED].
     */
    private fun runPass(
        session: Session,
        geometry: FrameGeometry,
        targetsUs: LongArray,
        cancelled: () -> Boolean,
        bufferProvider: () -> IntArray?,
        sink: DecodedFrameSink,
        gate: ((Int, IntArray) -> Boolean)?
    ): PassEnd {
        var startIndex = 0
        if (session.codecUsable) {
            val display = session.display
            var rejected = false
            var gatePending = gate != null
            val gatedSink = DecodedFrameSink { index, pixels, repeat ->
                if (gatePending && pixels != null && gate != null) {
                    gatePending = false
                    if (!gate(index, pixels)) {
                        rejected = true
                        return@DecodedFrameSink false
                    }
                }
                sink.onFrame(index, pixels, repeat)
            }
            val outcome = VideoFrameDecoder.decode(
                session.context, session.sourceUri, targetsUs, geometry.width, geometry.height,
                display?.rotation ?: 0, cancelled, bufferProvider, gatedSink
            )
            when (outcome) {
                is VideoFrameDecoder.Outcome.Completed -> return PassEnd.COMPLETED
                is VideoFrameDecoder.Outcome.Aborted -> {
                    if (!rejected) return PassEnd.ABORTED
                    session.codecUsable = false
                    CrashLogger.logCaught(
                        session.context, "GifExporter.codecRejected",
                        IllegalStateException("Frame decode sekuensial menyimpang dari referensi MediaMetadataRetriever; jalur lama dipakai.")
                    )
                    return PassEnd.REJECTED
                }
                is VideoFrameDecoder.Outcome.Unsupported -> {
                    session.codecUsable = false
                    CrashLogger.logCaught(
                        session.context, "GifExporter.codecUnsupported", IllegalStateException(outcome.reason)
                    )
                    startIndex = outcome.emitted
                }
                is VideoFrameDecoder.Outcome.Failed -> {
                    session.codecUsable = false
                    // Teks mentah (stacktrace) apa adanya, format & retensi sama dgn logCaught (prefix "error").
                    CrashLogger.logRaw(
                        session.context,
                        "error",
                        "=== Vidsize caught-exception log ===\nTag: GifExporter.codecFailed\n\n" + outcome.rawStackTrace
                    )
                    startIndex = outcome.emitted
                }
            }
        }
        // Jalur lama: satu pengambilan acak per frame via MediaMetadataRetriever.
        for (i in startIndex until targetsUs.size) {
            if (cancelled()) return PassEnd.ABORTED
            val bitmap = fetchFrame(session.retriever, targetsUs[i], session.params, geometry)
            if (bitmap == null) {
                if (!sink.onFrame(i, null, false)) return PassEnd.ABORTED
                continue
            }
            val buffer = bufferProvider()
            if (buffer == null) {
                bitmap.recycle()
                return PassEnd.ABORTED
            }
            bitmap.getPixels(buffer, 0, geometry.width, 0, 0, geometry.width, geometry.height)
            bitmap.recycle()
            if (!sink.onFrame(i, buffer, false)) return PassEnd.ABORTED
        }
        return PassEnd.COMPLETED
    }

    /** Membandingkan frame decode sekuensial [pixels] dgn frame referensi retriever pada [timeUs]; true bila cukup mirip (atau referensi tak ada). */
    private fun matchesReference(session: Session, geometry: FrameGeometry, timeUs: Long, pixels: IntArray): Boolean {
        val reference = fetchFrame(session.retriever, timeUs, session.params, geometry) ?: return true
        val referencePixels = IntArray(geometry.width * geometry.height)
        reference.getPixels(referencePixels, 0, geometry.width, 0, 0, geometry.width, geometry.height)
        reference.recycle()
        return FrameCompare.meanBlockDifference(pixels, referencePixels, geometry.width, geometry.height) <= GATE_MAX_DIFFERENCE
    }

    /** Waktu kumulatif (1/100 dtk, dibulatkan) di awal frame [index]; selisih berurutan = jeda yang rata-ratanya tepat 1000/fps. */
    private fun delayCentiseconds(index: Int, intervalMs: Double): Int = (index * intervalMs / 10.0).roundToInt()

    /** Ukuran tampil video (rotasi diperhitungkan) + rotasi, atau null bila metadata tak lengkap. */
    private fun readDisplayInfo(retriever: MediaMetadataRetriever): DisplayInfo? {
        val srcWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val srcHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val quarterTurn = rotation == 90 || rotation == 270
        val displayWidth = if (quarterTurn) srcHeight else srcWidth
        val displayHeight = if (quarterTurn) srcWidth else srcHeight
        if (displayWidth <= 0 || displayHeight <= 0) return null
        return DisplayInfo(displayWidth, displayHeight, rotation)
    }

    /** Menentukan ukuran keluaran [width] x [outputHeightFor] dan cara terbaik mengambil frame pada ukuran itu (jalur retriever). */
    private fun resolveGeometry(session: Session, width: Int): FrameGeometry? {
        val retriever = session.retriever
        val display = session.display
        if (display != null) {
            val height = outputHeightFor(width, display.width, display.height, session.square)
            val scaled = probeScaledRequest(retriever, session.startUs, session.params, width, height, display.width, display.height)
            if (scaled != null) return scaled
            return FrameGeometry(width, height, null)
        }
        val first = retriever.getFrameAtTime(session.startUs, MediaMetadataRetriever.OPTION_CLOSEST, session.params) ?: return null
        val h = outputHeightFor(width, first.width, first.height, session.square)
        first.recycle()
        return FrameGeometry(width, h, null)
    }

    /**
     * Mengambil frame pada [timeUs] dgn ukuran PERSIS [FrameGeometry]; bila decoder memberi ukuran lain, diregangkan (stretch) ke
     * ukuran itu (bukan di-crop/dipadding).
     */
    private fun fetchFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        params: MediaMetadataRetriever.BitmapParams,
        geometry: FrameGeometry
    ): Bitmap? {
        val request = geometry.request
        val frame = (
            if (request != null) {
                retriever.getScaledFrameAtTime(
                    timeUs, MediaMetadataRetriever.OPTION_CLOSEST, request.requestWidth, request.requestHeight, params
                )
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, params)
            }
            ) ?: return null
        if (frame.width <= 0 || frame.height <= 0) {
            frame.recycle()
            return null
        }
        if (frame.width == geometry.width && frame.height == geometry.height) return frame
        val scaled = Bitmap.createScaledBitmap(frame, geometry.width, geometry.height, true)
        if (scaled !== frame) frame.recycle()
        return scaled
    }

    /**
     * Permintaan `getScaledFrameAtTime` yang TERBUKTI lewat satu frame percobaan: ukuran [targetWidth] x [targetHeight] (persegi pada
     * "1:1 Stretch" -> decoder meregangkan sekaligus);
     * menguji urutan lebar/tinggi biasa lalu terbalik (decoder tertentu menukar keduanya). Null -> jalur decode ukuran penuh +
     * `createScaledBitmap` (juga bila tak ada pengecilan di kedua sumbu). Tinggi geometri SELALU [targetHeight] (bukan tinggi frame
     * percobaan): selisih 1 piksel dari pembulatan decoder diregangkan di [fetchFrame] agar resolusi akhir sama persis dgn label.
     */
    private fun probeScaledRequest(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        params: MediaMetadataRetriever.BitmapParams,
        targetWidth: Int,
        targetHeight: Int,
        displayWidth: Int,
        displayHeight: Int
    ): FrameGeometry? {
        if (targetWidth >= displayWidth && targetHeight >= displayHeight) return null
        for ((requestWidth, requestHeight) in listOf(targetWidth to targetHeight, targetHeight to targetWidth)) {
            val probe = retriever.getScaledFrameAtTime(
                timeUs, MediaMetadataRetriever.OPTION_CLOSEST, requestWidth, requestHeight, params
            ) ?: continue
            val matches = probe.width == targetWidth && abs(probe.height - targetHeight) <= 1
            probe.recycle()
            if (matches) return FrameGeometry(targetWidth, targetHeight, ScaledRequest(requestWidth, requestHeight))
        }
        return null
    }
}
