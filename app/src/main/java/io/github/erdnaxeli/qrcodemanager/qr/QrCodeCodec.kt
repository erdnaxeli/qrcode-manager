package io.github.erdnaxeli.qrcodemanager.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.ReaderException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure JVM QR encoding/decoding helpers built on ZXing so they work completely offline
 * and can be unit tested without Android dependencies.
 */
object QrCodeCodec {
    const val DEFAULT_QUIET_ZONE_MODULES = 2
    private val DOWNSCALE_MAX_DIMENSIONS = intArrayOf(1000, 640, 400)
    private const val QUIET_ZONE_PAD_RATIO = 0.06f
    private const val MIN_QUIET_ZONE_PAD_PX = 16

    fun encodeToMatrix(
        value: String,
        sizePx: Int,
        margin: Int = DEFAULT_QUIET_ZONE_MODULES,
    ): BitMatrix {
        require(value.isNotEmpty()) { "QR code value must not be empty." }
        require(sizePx > 0) { "QR code size must be positive." }
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to Charsets.UTF_8.name(),
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to margin,
        )
        return QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    }

    fun decodeFromLuminance(source: LuminanceSource): String? {
        return decodeFromGrayscale(
            width = source.width,
            height = source.height,
            grayscale = source.matrix,
        )
    }

    /**
     * Multi-pass offline QR decoding designed to handle both crisp digital images
     * and real-world photos (dim lighting, warm paper, large close-up QR codes,
     * tight crops, shadows, and inverted light-on-dark codes).
     */
    fun decodeFromGrayscale(width: Int, height: Int, grayscale: ByteArray): String? {
        if (width <= 0 || height <= 0 || grayscale.size < width * height) {
            return null
        }

        val reader = createReader()
        val baseSource = GrayscaleLuminanceSource(width, height, grayscale)

        // 1. Fast direct pass (handles most clean screenshots and photos).
        tryDecodeSource(reader, baseSource)?.let { return it }

        val histogram = IntArray(256)
        var minLum = 255
        var maxLum = 0
        for (i in 0 until width * height) {
            val v = grayscale[i].toInt() and 0xFF
            histogram[v]++
            if (v < minLum) minLum = v
            if (v > maxLum) maxLum = v
        }
        // Flat single-color image cannot contain a QR code.
        if (minLum == maxLum) {
            return null
        }

        // 2. Contrast-stretched grayscale (helps dim or warm-paper photos).
        if (minLum > 8 || maxLum < 247) {
            val stretched = stretchContrast(grayscale, width * height, minLum, maxLum)
            tryDecodeSource(reader, GrayscaleLuminanceSource(width, height, stretched))?.let { return it }
        }

        // 3. Otsu global thresholding (optimal for bimodal dark-ink on light-paper photos).
        val otsuThreshold = computeOtsuThreshold(histogram, width * height)
        val thresholded = applyThreshold(grayscale, width * height, otsuThreshold)
        tryDecodeSource(reader, GrayscaleLuminanceSource(width, height, thresholded))?.let { return it }

        // 4. Multi-scale downsampling (fixes HybridBinarizer failing when finder patterns
        // are larger than its 40x40 local block window in close-up photos).
        val maxDim = max(width, height)
        for (targetMax in DOWNSCALE_MAX_DIMENSIONS) {
            if (maxDim > targetMax) {
                val scaled = downscaleGrayscale(grayscale, width, height, targetMax)
                val scaledSource = GrayscaleLuminanceSource(scaled.width, scaled.height, scaled.data)
                tryDecodeSource(reader, scaledSource)?.let { return it }
                tryDecodeWithGlobal(reader, rotate90(scaledSource))?.let { return it }
            }
        }

        // 5. White quiet-zone padding (helps tightly cropped QR codes).
        val padded = padWithWhite(grayscale, width, height)
        tryDecodeSource(reader, GrayscaleLuminanceSource(padded.width, padded.height, padded.data))?.let { return it }

        // 6. 90-degree rotated global histogram pass (helps when shadows run parallel to rows).
        if (maxDim <= 1200) {
            tryDecodeWithGlobal(reader, rotate90(baseSource))?.let { return it }
        }

        // 7. Inverted luminance pass (white QR codes on dark backgrounds).
        tryDecodeSource(reader, baseSource.invert())?.let { return it }

        return null
    }

    private fun createReader(): MultiFormatReader {
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to Charsets.UTF_8.name(),
        )
        return MultiFormatReader().apply { setHints(hints) }
    }

    private fun tryDecodeSource(reader: MultiFormatReader, source: LuminanceSource): String? {
        tryDecode(reader, BinaryBitmap(HybridBinarizer(source)))?.let { return it }
        tryDecode(reader, BinaryBitmap(GlobalHistogramBinarizer(source)))?.let { return it }
        return null
    }

    private fun tryDecodeWithGlobal(reader: MultiFormatReader, source: LuminanceSource): String? {
        return tryDecode(reader, BinaryBitmap(GlobalHistogramBinarizer(source)))
    }

    private fun tryDecode(reader: MultiFormatReader, bitmap: BinaryBitmap): String? {
        return try {
            val text = reader.decodeWithState(bitmap).text
            if (!text.isNullOrEmpty()) text else null
        } catch (_: ReaderException) {
            // Catch NotFoundException, ChecksumException, and FormatException so fallback strategies run.
            null
        } finally {
            reader.reset()
        }
    }

    private fun stretchContrast(src: ByteArray, size: Int, minLum: Int, maxLum: Int): ByteArray {
        val range = max(1, maxLum - minLum)
        val out = ByteArray(size)
        for (i in 0 until size) {
            val v = src[i].toInt() and 0xFF
            out[i] = (((v - minLum) * 255) / range).coerceIn(0, 255).toByte()
        }
        return out
    }

    private fun computeOtsuThreshold(histogram: IntArray, totalPixels: Int): Int {
        var sum = 0.0
        for (i in 0..255) {
            sum += i * histogram[i].toDouble()
        }
        var sumB = 0.0
        var weightB = 0
        var maxVariance = -1.0
        var threshold = 128

        for (t in 0..255) {
            weightB += histogram[t]
            if (weightB == 0) continue
            val weightF = totalPixels - weightB
            if (weightF == 0) break

            sumB += t * histogram[t].toDouble()
            val meanB = sumB / weightB
            val meanF = (sum - sumB) / weightF
            val diff = meanB - meanF
            val variance = weightB.toDouble() * weightF.toDouble() * diff * diff
            if (variance > maxVariance) {
                maxVariance = variance
                threshold = t
            }
        }
        return threshold
    }

    private fun applyThreshold(src: ByteArray, size: Int, threshold: Int): ByteArray {
        val out = ByteArray(size)
        for (i in 0 until size) {
            val v = src[i].toInt() and 0xFF
            out[i] = if (v < threshold) 0 else 255.toByte()
        }
        return out
    }

    private class GrayImage(val width: Int, val height: Int, val data: ByteArray)

    private fun downscaleGrayscale(src: ByteArray, width: Int, height: Int, targetMax: Int): GrayImage {
        val scale = targetMax.toDouble() / max(width, height).toDouble()
        val dstW = max(1, (width * scale).roundToInt())
        val dstH = max(1, (height * scale).roundToInt())
        val out = ByteArray(dstW * dstH)

        for (dy in 0 until dstH) {
            val sy0 = (dy * height) / dstH
            val sy1 = max(sy0 + 1, ((dy + 1) * height) / dstH).coerceAtMost(height)
            val dstRow = dy * dstW
            for (dx in 0 until dstW) {
                val sx0 = (dx * width) / dstW
                val sx1 = max(sx0 + 1, ((dx + 1) * width) / dstW).coerceAtMost(width)
                var sum = 0
                var count = 0
                for (sy in sy0 until sy1) {
                    val srcRow = sy * width
                    for (sx in sx0 until sx1) {
                        sum += src[srcRow + sx].toInt() and 0xFF
                        count++
                    }
                }
                out[dstRow + dx] = (sum / count).toByte()
            }
        }
        return GrayImage(dstW, dstH, out)
    }

    private fun padWithWhite(src: ByteArray, width: Int, height: Int): GrayImage {
        val pad = max(MIN_QUIET_ZONE_PAD_PX, (max(width, height) * QUIET_ZONE_PAD_RATIO).roundToInt())
        val dstW = width + 2 * pad
        val dstH = height + 2 * pad
        val out = ByteArray(dstW * dstH) { 255.toByte() }
        for (y in 0 until height) {
            System.arraycopy(src, y * width, out, (y + pad) * dstW + pad, width)
        }
        return GrayImage(dstW, dstH, out)
    }

    private fun rotate90(source: LuminanceSource): LuminanceSource {
        val w = source.width
        val h = source.height
        val src = source.matrix
        val rotated = ByteArray(w * h)
        for (y in 0 until h) {
            val srcRow = y * w
            for (x in 0 until w) {
                rotated[x * h + (h - 1 - y)] = src[srcRow + x]
            }
        }
        return GrayscaleLuminanceSource(h, w, rotated)
    }

    private class GrayscaleLuminanceSource(
        width: Int,
        height: Int,
        private val data: ByteArray,
    ) : LuminanceSource(width, height) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            require(y in 0 until height) { "Requested row is outside the image: $y" }
            val result = if (row == null || row.size < width) ByteArray(width) else row
            System.arraycopy(data, y * width, result, 0, width)
            return result
        }

        override fun getMatrix(): ByteArray = data
    }
}
