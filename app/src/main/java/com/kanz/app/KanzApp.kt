package com.kanz.app

import android.app.Application
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.streamingaead.StreamingAeadConfig

class KanzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Register Tink primitives once, before any crypto call.
        AeadConfig.register()
        StreamingAeadConfig.register()
    }
}
