package com.example.vision

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val TAG = "CameraFrameProcessor"
private const val MAX_DIMENSION_PX = 768

class CameraFrameProcessor(
    private val fpsProvider: () -> Int = { 1 },
    private val onFrameCaptured: (jpegBytes: ByteArray, previewBitmap: Bitmap) -> Unit,
) : ImageAnalysis.Analyzer {

    private var lastFrameTimestampMs = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            val minIntervalMs = 1000L / fpsProvider().coerceIn(1, 2)
            if (now - lastFrameTimestampMs < minIntervalMs) {
                return
            }
            lastFrameTimestampMs = now

            val rawBitmap = image.toBitmap()
            val rotation = image.imageInfo.rotationDegrees
            val rotated = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    .also { if (it !== rawBitmap) rawBitmap.recycle() }
            } else {
                rawBitmap
            }

            val scaled = scaleBitmapToMax(rotated, MAX_DIMENSION_PX)
            if (scaled !== rotated) rotated.recycle()

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
            onFrameCaptured(out.toByteArray(), scaled)
        } catch (e: Exception) {
            Log.w(TAG, "Frame processing failed", e)
        } finally {
            image.close()
        }
    }
}

fun scaleBitmapToMax(bitmap: Bitmap, maxDimension: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDimension) return bitmap
    val ratio = maxDimension.toFloat() / maxSide.toFloat()
    val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
}
