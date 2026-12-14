package com.iqoohack.kavachpay.ml

import android.graphics.Rect
import android.media.Image
import kotlin.math.abs

object QrTamperDetector {

    /**
     * Fast (<3ms) on-device Y-plane boundary contrast check around a detected QR bounding box.
     * Detects sharp pasted-sticker borders around the QR quiet zone.
     */
    fun isStickerOverlaySuspected(image: Image, box: Rect?): Boolean {
        if (box == null) return false
        val plane = image.planes.firstOrNull() ?: return false
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val width = image.width
        val height = image.height

        val pad = 12
        val left = (box.left - pad).coerceIn(1, width - 2)
        val right = (box.right + pad).coerceIn(1, width - 2)
        val top = (box.top - pad).coerceIn(1, height - 2)
        val bottom = (box.bottom + pad).coerceIn(1, height - 2)
        if (right <= left + 20 || bottom <= top + 20) return false

        var strongEdges = 0
        var samples = 0

        // Sample horizontal border lines above & below QR box
        for (x in left..right step 6) {
            val gTop = abs(luma(buffer, rowStride, x, top) - luma(buffer, rowStride, x, (top - 3).coerceAtLeast(0)))
            val gBot = abs(luma(buffer, rowStride, x, bottom) - luma(buffer, rowStride, x, (bottom + 3).coerceAtMost(height - 1)))
            if (gTop > 55) strongEdges++
            if (gBot > 55) strongEdges++
            samples += 2
        }

        if (samples == 0) return false
        val edgeRatio = strongEdges.toFloat() / samples.toFloat()
        return edgeRatio > 0.62f
    }

    private fun luma(buffer: java.nio.ByteBuffer, rowStride: Int, x: Int, y: Int): Int {
        val idx = y * rowStride + x
        return if (idx in 0 until buffer.limit()) buffer.get(idx).toInt() and 0xFF else 128
    }
}
