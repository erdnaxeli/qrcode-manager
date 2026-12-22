package io.github.erdnaxeli.qrcodemanager

import android.content.Context
import io.github.erdnaxeli.qrcodemanager.data.AppDatabase
import io.github.erdnaxeli.qrcodemanager.data.QrCodeRepository
import io.github.erdnaxeli.qrcodemanager.data.RoomQrCodeRepository
import io.github.erdnaxeli.qrcodemanager.qr.AndroidQrCodeImageDecoder
import io.github.erdnaxeli.qrcodemanager.qr.QrCodeGenerator
import io.github.erdnaxeli.qrcodemanager.qr.QrCodeImageDecoder
import io.github.erdnaxeli.qrcodemanager.qr.ZxingQrCodeGenerator

class AppContainer(context: Context) {
    private val database: AppDatabase = AppDatabase.getInstance(context)

    val repository: QrCodeRepository = RoomQrCodeRepository(database.qrCodeDao())
    val qrCodeGenerator: QrCodeGenerator = ZxingQrCodeGenerator()
    val qrCodeImageDecoder: QrCodeImageDecoder = AndroidQrCodeImageDecoder(context.applicationContext)
}
