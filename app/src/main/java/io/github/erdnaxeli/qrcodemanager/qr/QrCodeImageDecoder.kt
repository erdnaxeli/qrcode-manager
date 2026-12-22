package io.github.erdnaxeli.qrcodemanager.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

sealed interface DecodeResult {
    data class Success(val value: String) : DecodeResult
    data object NoQrCodeFound : DecodeResult
    data object UnreadableImage : DecodeResult
}

interface QrCodeImageDecoder {
    suspend fun decode(uriString: String): DecodeResult
}

class AndroidQrCodeImageDecoder(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : QrCodeImageDecoder {
    override suspend fun decode(uriString: String): DecodeResult = withContext(dispatcher) {
        val uri = try {
            Uri.parse(uriString)
        } catch (_: Throwable) {
            return@withContext DecodeResult.UnreadableImage
        }
        val bitmap = decodeSampledBitmap(uri) ?: return@withContext DecodeResult.UnreadableImage
        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val grayscale = argbToGrayscaleOverWhite(pixels)
            val value = QrCodeCodec.decodeFromGrayscale(width, height, grayscale)
            if (value != null) {
                DecodeResult.Success(value)
            } else {
                DecodeResult.NoQrCodeFound
            }
        } catch (_: Throwable) {
            DecodeResult.UnreadableImage
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Converts ARGB pixels into grayscale while compositing transparency onto pure white
     * so transparent PNG QR codes do not collapse to solid black.
     */
    private fun argbToGrayscaleOverWhite(pixels: IntArray): ByteArray {
        val out = ByteArray(pixels.size)
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val a = (pixel ushr 24) and 0xFF
            var r = (pixel ushr 16) and 0xFF
            var g = (pixel ushr 8) and 0xFF
            var b = pixel and 0xFF
            if (a < 255) {
                val invA = 255 - a
                r = (r * a + 255 * invA) / 255
                g = (g * a + 255 * invA) / 255
                b = (b * a + 255 * invA) / 255
            }
            out[i] = ((r + (g shl 1) + b) ushr 2).toByte()
        }
        return out
    }

    private fun decodeSampledBitmap(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsOk = try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
                true
            } ?: false
        } catch (_: Throwable) {
            false
        }
        if (!boundsOk || boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return null
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimension = MAX_DECODE_DIMENSION_PX,
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        return try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        val largest = max(width, height)
        while (largest / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    companion object {
        private const val MAX_DECODE_DIMENSION_PX = 2048
    }
}
