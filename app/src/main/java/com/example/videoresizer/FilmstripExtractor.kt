package com.example.videoresizer

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Extracts a handful of evenly-spaced frames from a video, for use as a trim-scrubber filmstrip. */
object FilmstripExtractor {

    private const val CACHE_BYTES = 8 * 1024 * 1024
    private const val MAX_ASPECT = 4
    private const val RETRY_DELAY_MS = 350L

    /** Satu decode sekaligus: ganti video cepat tak membuat decode lama dan baru berebut codec (hasilnya bingkai null). */
    private val decodeLock = Mutex()

    /** Strip yang sudah lengkap, supaya video yang sama tampil lagi tanpa decode ulang. */
    private val cache = object : LruCache<String, List<Bitmap>>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: List<Bitmap>): Int = value.sumOf { it.byteCount }
    }

    /**
     * Memancarkan strip yang tumbuh satu frame demi satu (hingga [count]) tersebar merata sepanjang video.
     * Decode berjalan di IO; membatalkan pengumpul menghentikan decode pada frame berikutnya.
     */
    fun stream(context: Context, uri: Uri, durationMs: Long, count: Int, targetHeightPx: Int = 160): Flow<List<Bitmap>> =
        flow {
            if (durationMs <= 0 || count <= 0) return@flow
            val key = "$uri|$durationMs|$count|$targetHeightPx"
            val cached = cache.get(key)
            if (cached != null) {
                emit(cached)
            } else {
                decodeLock.withLock {
                    var frames = decode(context, uri, durationMs, count, targetHeightPx)
                    if (frames.isEmpty()) {
                        // Codec masih dipakai pratinjau yang sedang menyiapkan diri: coba sekali lagi, jangan biarkan kosong.
                        delay(RETRY_DELAY_MS)
                        frames = decode(context, uri, durationMs, count, targetHeightPx)
                    }
                    if (frames.size == count) cache.put(key, frames)
                }
            }
        }.flowOn(Dispatchers.IO)

    /** Memancarkan strip bertahap dan mengembalikan frame yang berhasil didapat. */
    private suspend fun FlowCollector<List<Bitmap>>.decode(
        context: Context,
        uri: Uri,
        durationMs: Long,
        count: Int,
        height: Int
    ): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            val opened = runCatching { retriever.setDataSource(context, uri) }.isSuccess
            var lastSync: Bitmap? = null
            for (i in 0 until if (opened) count else 0) {
                currentCoroutineContext().ensureActive()
                val fraction = if (count == 1) 0.0 else i.toDouble() / (count - 1)
                val timeUs = (fraction * durationMs * 1000).toLong()
                // Keyframe dulu (cepat). Seek presisi hanya bila keyframe-nya sama dengan posisi sebelumnya (GOP panjang).
                val sync = frameAt(retriever, timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, height)
                val repeated = sync != null && lastSync?.sameAs(sync) == true
                val exact = if (repeated) frameAt(retriever, timeUs, MediaMetadataRetriever.OPTION_CLOSEST, height) else null
                lastSync = sync
                val frame = exact ?: sync ?: frames.lastOrNull() ?: continue
                frames.add(frame)
                emit(frames.toList())
            }
        } finally {
            retriever.release()
        }
        return frames
    }

    private fun frameAt(retriever: MediaMetadataRetriever, timeUs: Long, option: Int, height: Int): Bitmap? =
        runCatching { retriever.getScaledFrameAtTime(timeUs, option, height * MAX_ASPECT, height) }.getOrNull()
            ?: runCatching { retriever.getFrameAtTime(timeUs, option)?.let { shrink(it, height) } }.getOrNull()

    /** Cadangan untuk codec yang menolak decode berskala. */
    private fun shrink(frame: Bitmap, height: Int): Bitmap {
        val width = (frame.width * height / frame.height).coerceAtLeast(1)
        return Bitmap.createScaledBitmap(frame, width, height, true)
    }
}
