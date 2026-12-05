package com.cartoonplayer.app.art

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import kotlin.math.sqrt

object FrameQuality {
    /** Mean and standard deviation of brightness samples (0..255). */
    fun stats(luma: IntArray): Pair<Double, Double> {
        if (luma.isEmpty()) return 0.0 to 0.0
        val mean = luma.average()
        val variance = luma.sumOf { (it - mean) * (it - mean) } / luma.size
        return mean to sqrt(variance)
    }

    /** Rejects near-black, near-white and flat frames. */
    fun isUsable(mean: Double, std: Double): Boolean = mean in 28.0..235.0 && std >= 10.0

    fun lumaSamples(bmp: Bitmap, grid: Int = 24): IntArray {
        val out = IntArray(grid * grid)
        var k = 0
        for (y in 0 until grid) {
            for (x in 0 until grid) {
                val px = bmp.getPixel((x * bmp.width) / grid, (y * bmp.height) / grid)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                out[k++] = (r * 299 + g * 587 + b * 114) / 1000
            }
        }
        return out
    }
}

object ThumbnailGenerator {
    private const val MAX_WIDTH = 480
    private val FRACTIONS = doubleArrayOf(0.10, 0.20, 0.30, 0.45, 0.60)

    /** Writes a small JPEG frame of [videoUri] to [out]. Throws if the video can't be read. */
    fun generate(context: Context, videoUri: Uri, out: File) {
        val retriever = MediaMetadataRetriever()
        var best: Bitmap? = null
        try {
            retriever.setDataSource(context, videoUri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val times = if (durationMs > 0) {
                FRACTIONS.map { (durationMs * it * 1000).toLong() }
            } else {
                listOf(5_000_000L)
            }
            var bestScore = -1.0
            for (t in times) {
                val raw = retriever.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val bmp = scaleDown(raw)
                val (mean, std) = FrameQuality.stats(FrameQuality.lumaSamples(bmp))
                val usable = FrameQuality.isUsable(mean, std)
                val score = if (usable) 1000.0 + std else mean + std
                if (score > bestScore) {
                    best?.recycle()
                    best = bmp
                    bestScore = score
                } else {
                    bmp.recycle()
                }
                if (usable) break
            }
            val chosen = best ?: throw IllegalStateException("No frame could be read")
            out.parentFile?.mkdirs()
            val tmp = File(out.parentFile, out.name + ".tmp")
            tmp.outputStream().use { chosen.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            if (!tmp.renameTo(out)) {
                tmp.copyTo(out, overwrite = true)
                tmp.delete()
            }
        } finally {
            best?.recycle()
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun scaleDown(raw: Bitmap): Bitmap {
        if (raw.width <= MAX_WIDTH) return raw
        val h = (raw.height.toLong() * MAX_WIDTH / raw.width).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, MAX_WIDTH, h, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}
