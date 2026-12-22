package io.github.erdnaxeli.qrcodemanager.qr

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface QrCodeGenerator {
    suspend fun generate(value: String, sizePx: Int = DEFAULT_SIZE_PX): Bitmap?

    companion object {
        const val DEFAULT_SIZE_PX = 1024
    }
}

class ZxingQrCodeGenerator(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : QrCodeGenerator {
    override suspend fun generate(value: String, sizePx: Int): Bitmap? = withContext(dispatcher) {
        try {
            val matrix = QrCodeCodec.encodeToMatrix(value = value, sizePx = sizePx)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val rowOffset = y * width
                for (x in 0 until width) {
                    pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
