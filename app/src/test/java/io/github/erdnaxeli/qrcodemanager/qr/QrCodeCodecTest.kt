package io.github.erdnaxeli.qrcodemanager.qr

import com.google.zxing.RGBLuminanceSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeCodecTest {
    @Test
    fun roundTripAsciiUrl() {
        val payload = "https://example.org/loyalty?card=123456&tier=gold"
        assertEquals(payload, encodeThenDecode(payload))
    }

    @Test
    fun roundTripUtf8AndAccents() {
        val payload = "Carte café — été 2026 🚀\nNom : Élodie"
        assertEquals(payload, encodeThenDecode(payload))
    }

    @Test
    fun roundTripLongPayload() {
        val payload = "TOKEN-" + "A1b2C3d4".repeat(40)
        assertEquals(payload, encodeThenDecode(payload))
    }

    @Test
    fun decodeBlankImageReturnsNull() {
        val width = 200
        val height = 200
        val whitePixels = IntArray(width * height) { 0xFFFFFFFF.toInt() }
        val source = RGBLuminanceSource(width, height, whitePixels)
        assertNull(QrCodeCodec.decodeFromLuminance(source))
    }

    @Test(expected = IllegalArgumentException::class)
    fun encodeEmptyStringThrows() {
        QrCodeCodec.encodeToMatrix(value = "", sizePx = 256)
    }

    @Test
    fun encodedMatrixHasWhiteQuietZone() {
        val matrix = QrCodeCodec.encodeToMatrix(value = "test", sizePx = 300, margin = 2)
        assertTrue(!matrix.get(0, 0))
        assertTrue(!matrix.get(matrix.width - 1, matrix.height - 1))
    }

    @Test
    fun decodeDimLowContrastPhoto() {
        val payload = "2026TEST001234"
        val matrix = QrCodeCodec.encodeToMatrix(value = payload, sizePx = 900, margin = 3)
        val gray = ByteArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            val rowOffset = y * matrix.width
            for (x in 0 until matrix.width) {
                // Simulate warm dim paper with slight gradient (115..170) and dark ink (15).
                val paper = 115 + (y * 55) / matrix.height
                gray[rowOffset + x] = (if (matrix.get(x, y)) 15 else paper).toByte()
            }
        }
        assertEquals(payload, QrCodeCodec.decodeFromGrayscale(matrix.width, matrix.height, gray))
    }

    @Test
    fun decodeTightlyCroppedLargeQr() {
        val payload = "CROPPED-QR-99"
        val matrix = QrCodeCodec.encodeToMatrix(value = payload, sizePx = 1100, margin = 0)
        val gray = ByteArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            val rowOffset = y * matrix.width
            for (x in 0 until matrix.width) {
                gray[rowOffset + x] = if (matrix.get(x, y)) 0 else 200.toByte()
            }
        }
        assertEquals(payload, QrCodeCodec.decodeFromGrayscale(matrix.width, matrix.height, gray))
    }

    @Test
    fun decodeInvertedQr() {
        val payload = "INVERTED-QR"
        val matrix = QrCodeCodec.encodeToMatrix(value = payload, sizePx = 512, margin = 2)
        val gray = ByteArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            val rowOffset = y * matrix.width
            for (x in 0 until matrix.width) {
                gray[rowOffset + x] = if (matrix.get(x, y)) 255.toByte() else 0
            }
        }
        assertEquals(payload, QrCodeCodec.decodeFromGrayscale(matrix.width, matrix.height, gray))
    }

    private fun encodeThenDecode(value: String): String? {
        val matrix = QrCodeCodec.encodeToMatrix(value = value, sizePx = 512)
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            val rowOffset = y * matrix.width
            for (x in 0 until matrix.width) {
                pixels[rowOffset + x] = if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        return QrCodeCodec.decodeFromLuminance(source)
    }
}
