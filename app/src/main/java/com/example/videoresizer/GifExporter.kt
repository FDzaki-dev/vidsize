package com.example.videoresizer

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

sealed class GifExportResult {
    /** [width]/[height]/[sizeBytes] = hasil nyata (lebar bisa lebih kecil dari permintaan bila anggaran 13 MB memaksa). */
    data class Success(
        val outputFile: File,
        val frameCount: Int,
        val width: Int = 0,
        val height: Int = 0,
        val sizeBytes: Long = 0L
    ) : GifExportResult()

    data class Failure(val reason: String) : GifExportResult()
}

/**
 * Mengubah rentang video menjadi GIF animasi. Batch 114: seluruh alur STREAMING (satu frame di memori pada satu waktu),
 * sehingga 30 fps / 500+ px tidak lagi memuat ratusan bitmap sekaligus.
 *
 * Alur: (1) ambil beberapa frame sampel merata sepanjang klip -> palet global median-cut 255 warna ([GifColorHistogram]);
 * (2) tiap frame diambil lewat [MediaMetadataRetriever], dipetakan ke palet dengan dithering ordered dan dikodekan delta
 * terhadap frame sebelumnya ([GifFrameQuantizer]: hanya area yang berubah ditulis, sisanya transparan), lalu langsung
 * ditulis ke berkas ([GifStreamWriter]); (3) [GifSizeGovernor] menyesuaikan toleransi delta selama proses agar ukuran akhir
 * tidak melewati [MAX_OUTPUT_BYTES]; bila toleransi terlonggar pun tak cukup, proses diulang dengan lebar lebih kecil.
 *
 * Sengaja terpisah dari pipeline VideoResizer/Transformer: GIF bukan codec yang bisa dituju Transformer.
 *
 * Panggil dari dispatcher latar (mis. Dispatchers.Default): pengambilan frame, kuantisasi, dan LZW sinkron.
 */
object GifExporter {

    /**
     * Batas atas jumlah frame (30 fps x 15 dtk): pagar pengaman waktu proses; UI memperkirakan jumlah frame lebih dulu dan
     * menonaktifkan tombol sebelum mencapainya.
     */
    const val MAX_FRAMES = 450

    /** Batas KERAS ukuran berkas GIF (13 MB desimal); hasil tak pernah dikembalikan sebagai sukses bila melebihinya. */
    const val MAX_OUTPUT_BYTES = 13_000_000L

    /** Sasaran pengendali ukuran (sedikit di bawah batas keras agar ada ruang untuk varians frame). */
    private const val TARGET_OUTPUT_BYTES = 12_000_000L

    private const val WRITE_BUFFER_BYTES = 64 * 1024
    private const val PALETTE_SAMPLE_FRAMES = 10
    private const val PALETTE_SAMPLE_PIXELS = 60_000
    private const val PALETTE_COLORS = 255
    private const val PALETTE_PROGRESS_PERCENT = 10
    private const val MAX_ATTEMPTS = 3
    private const val MIN_WIDTH = 160
    private const val MIN_DELAY_CS = 2

    /** Hasil satu percobaan encoding pada satu lebar. */
    private sealed class Attempt {
        class Done(val width: Int, val height: Int, val frames: Int, val bytes: Long) : Attempt()
        class Overflow(val projectedBytes: Long) : Attempt()
        object Cancelled : Attempt()
        object NoFrames : Attempt()
    }

    /** Ukuran bingkai keluaran + permintaan `getScaledFrameAtTime` (null = jalur decode penuh + skala manual). */
    private class FrameGeometry(val width: Int, val height: Int, val request: ScaledRequest?)

    private class ScaledRequest(val requestWidth: Int, val requestHeight: Int)

    fun export(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        fps: Int,
        targetWidth: Int,
        outputFile: File,
        onProgress: (Int) -> Unit,
        isCancelled: () -> Boolean = { false }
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
                val display = readDisplaySize(retriever)
                // Jangan memperbesar melebihi lebar sumber: hanya menambah ukuran file tanpa menambah detail.
                var width = if (display != null) min(targetWidth, display.first) else targetWidth
                var result: GifExportResult = GifExportResult.Failure("Tidak ada frame yang berhasil diambil dari video ini.")
                for (attempt in 1..MAX_ATTEMPTS) {
                    val last = attempt == MAX_ATTEMPTS
                    val outcome = encodeOnce(
                        retriever, display, startMs * 1000, clipMs, frameCount, intervalMs, width, outputFile, onProgress, isCancelled, !last
                    )
                    var shrinkFrom = 0L
                    when (outcome) {
                        is Attempt.Cancelled -> {
                            runCatching { outputFile.delete() }
                            result = GifExportResult.Failure("Dibatalkan.")
                        }
                        is Attempt.NoFrames -> {
                            runCatching { outputFile.delete() }
                            result = GifExportResult.Failure("Tidak ada frame yang berhasil diambil dari video ini.")
                        }
                        is Attempt.Overflow -> shrinkFrom = outcome.projectedBytes
                        is Attempt.Done -> {
                            if (outcome.bytes <= MAX_OUTPUT_BYTES) {
                                onProgress(100)
                                result = GifExportResult.Success(outputFile, outcome.frames, outcome.width, outcome.height, outcome.bytes)
                            } else {
                                shrinkFrom = outcome.bytes
                            }
                        }
                    }
                    if (shrinkFrom == 0L) break
                    val smaller = shrunkWidth(width, shrinkFrom)
                    if (last || smaller >= width) {
                        runCatching { outputFile.delete() }
                        result = GifExportResult.Failure(
                            "Ukuran GIF melebihi 13 MB walau lebar sudah diperkecil. Persingkat rentang trim atau turunkan fps/lebar."
                        )
                        break
                    }
                    width = smaller
                }
                result
            }
        } finally {
            retriever.release()
        }
    }

    /** Lebar baru (berbanding sqrt rasio ukuran) agar sasaran tercapai dengan margin; bisa tak lebih kecil bila sudah di batas bawah. */
    private fun shrunkWidth(width: Int, observedBytes: Long): Int {
        val ratio = TARGET_OUTPUT_BYTES.toDouble() / observedBytes.coerceAtLeast(1L)
        val scaled = (width * sqrt(ratio) * 0.95).toInt()
        val bounded = if (scaled >= width) (width * 0.9).toInt() else scaled
        return max(MIN_WIDTH, bounded)
    }

    /** Satu percobaan penuh pada lebar [width]: palet sampel, lalu frame demi frame ke [outputFile]. */
    private fun encodeOnce(
        retriever: MediaMetadataRetriever,
        display: Pair<Int, Int>?,
        startUs: Long,
        clipMs: Long,
        frameCount: Int,
        intervalMs: Double,
        width: Int,
        outputFile: File,
        onProgress: (Int) -> Unit,
        isCancelled: () -> Boolean,
        allowAbort: Boolean
    ): Attempt {
        val params = MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 }
        val geometry = resolveGeometry(retriever, params, startUs, width, display) ?: return Attempt.NoFrames
        val w = geometry.width
        val h = geometry.height
        val pixels = IntArray(w * h)
        val startMs = startUs / 1000

        // (1) Palet global dari frame sampel yang tersebar merata.
        val histogram = GifColorHistogram()
        val sampleCount = min(frameCount, PALETTE_SAMPLE_FRAMES)
        val stride = max(1, (w * h) / PALETTE_SAMPLE_PIXELS) or 1
        var sampled = 0
        for (j in 0 until sampleCount) {
            if (isCancelled()) return Attempt.Cancelled
            val timeMs = startMs + ((j + 0.5) * clipMs / sampleCount).toLong()
            val bmp = fetchFrame(retriever, timeMs * 1000, params, geometry) ?: continue
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            bmp.recycle()
            histogram.add(pixels, w * h, stride)
            sampled++
            onProgress(((j + 1) * PALETTE_PROGRESS_PERCENT) / sampleCount)
        }
        if (sampled == 0) return Attempt.NoFrames
        val quantizer = GifFrameQuantizer(histogram.buildPalette(PALETTE_COLORS), w, h)
        val governor = GifSizeGovernor(frameCount, TARGET_OUTPUT_BYTES, MAX_OUTPUT_BYTES)
        val blank = ByteArray(1) { quantizer.transparentIndex.toByte() }

        // (2) Frame demi frame -> delta -> berkas.
        var fetched = 0
        var written = 0
        var aborted: Attempt? = null
        FileOutputStream(outputFile).buffered(WRITE_BUFFER_BYTES).use { out ->
            val writer = GifStreamWriter(out, w, h, quantizer.writerPalette)
            for (i in 0 until frameCount) {
                if (isCancelled()) {
                    aborted = Attempt.Cancelled
                    break
                }
                val delay = max(MIN_DELAY_CS, delayCentiseconds(i + 1, intervalMs) - delayCentiseconds(i, intervalMs))
                val before = writer.bytesWritten
                val timeMs = startMs + (i * intervalMs).toLong()
                val bmp = fetchFrame(retriever, timeMs * 1000, params, geometry)
                var changed = false
                if (bmp != null) {
                    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
                    bmp.recycle()
                    fetched++
                    changed = quantizer.quantize(pixels, governor.toleranceWeighted())
                }
                if (changed) {
                    quantizer.writeRegion(writer, delay)
                } else {
                    // Frame tak berubah / gagal diambil: satu piksel transparan menjaga jeda waktu tetap benar.
                    writer.writeFrame(blank, 0, 0, 1, 1, delay, quantizer.transparentIndex)
                }
                written++
                val totalBytes = writer.bytesWritten
                governor.record(i + 1, totalBytes - before, totalBytes)
                onProgress(PALETTE_PROGRESS_PERCENT + ((i + 1) * (100 - PALETTE_PROGRESS_PERCENT)) / frameCount)
                if (allowAbort && governor.isHopeless(i + 1, totalBytes)) {
                    aborted = Attempt.Overflow(governor.projectedTotalBytes(i + 1, totalBytes) ?: totalBytes)
                    break
                }
            }
            if (aborted == null) writer.finish()
        }
        val abortedResult = aborted
        if (abortedResult != null) {
            runCatching { outputFile.delete() }
            return abortedResult
        }
        if (fetched == 0) return Attempt.NoFrames
        return Attempt.Done(w, h, written, outputFile.length())
    }

    /** Waktu kumulatif (1/100 dtk, dibulatkan) di awal frame [index]; selisih berurutan = jeda yang rata-ratanya tepat 1000/fps. */
    private fun delayCentiseconds(index: Int, intervalMs: Double): Int = (index * intervalMs / 10.0).roundToInt()

    /** Ukuran tampilan video (rotasi diperhitungkan), atau null bila metadata tak lengkap. */
    private fun readDisplaySize(retriever: MediaMetadataRetriever): Pair<Int, Int>? {
        val srcWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
        val srcHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val quarterTurn = rotation == 90 || rotation == 270
        val displayWidth = if (quarterTurn) srcHeight else srcWidth
        val displayHeight = if (quarterTurn) srcWidth else srcHeight
        if (displayWidth <= 0 || displayHeight <= 0) return null
        return Pair(displayWidth, displayHeight)
    }

    /** Menentukan ukuran keluaran [width] x tinggi proporsional dan cara terbaik mengambil frame pada ukuran itu. */
    private fun resolveGeometry(
        retriever: MediaMetadataRetriever,
        params: MediaMetadataRetriever.BitmapParams,
        startUs: Long,
        width: Int,
        display: Pair<Int, Int>?
    ): FrameGeometry? {
        if (display != null) {
            val scaled = probeScaledRequest(retriever, startUs, params, width, display.first, display.second)
            if (scaled != null) return scaled
            val h = (display.second.toLong() * width / display.first).toInt().coerceAtLeast(1)
            return FrameGeometry(width, h, null)
        }
        val first = retriever.getFrameAtTime(startUs, MediaMetadataRetriever.OPTION_CLOSEST, params) ?: return null
        val h = (first.height.toLong() * width / first.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
        first.recycle()
        return FrameGeometry(width, h, null)
    }

    /** Mengambil frame pada [timeUs] dengan ukuran PERSIS [FrameGeometry] (skala manual bila decoder memberi ukuran lain). */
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
     * Geometri keluaran yang TERBUKTI lewat satu frame percobaan [MediaMetadataRetriever.getScaledFrameAtTime]: lebar
     * [targetWidth] dengan rasio tampilan sumber; menguji urutan lebar/tinggi biasa lalu terbalik (decoder tertentu menukar
     * keduanya). Null -> jalur decode ukuran penuh + `createScaledBitmap` (juga bila tak ada pengecilan). Tinggi keluaran
     * diambil dari frame percobaan itu sendiri agar tak ada penskalaan ulang 1 piksel per frame.
     */
    private fun probeScaledRequest(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        params: MediaMetadataRetriever.BitmapParams,
        targetWidth: Int,
        displayWidth: Int,
        displayHeight: Int
    ): FrameGeometry? {
        if (targetWidth >= displayWidth) return null
        val targetHeight = (displayHeight.toLong() * targetWidth / displayWidth).toInt().coerceAtLeast(1)
        for ((requestWidth, requestHeight) in listOf(targetWidth to targetHeight, targetHeight to targetWidth)) {
            val probe = retriever.getScaledFrameAtTime(
                timeUs, MediaMetadataRetriever.OPTION_CLOSEST, requestWidth, requestHeight, params
            ) ?: continue
            val resultHeight = probe.height
            val matches = probe.width == targetWidth && abs(resultHeight - targetHeight) <= 1
            probe.recycle()
            if (matches) return FrameGeometry(targetWidth, resultHeight, ScaledRequest(requestWidth, requestHeight))
        }
        return null
    }
}
