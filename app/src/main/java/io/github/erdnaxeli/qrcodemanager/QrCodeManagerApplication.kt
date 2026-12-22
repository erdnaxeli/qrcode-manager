package io.github.erdnaxeli.qrcodemanager

import android.app.Application

class QrCodeManagerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
