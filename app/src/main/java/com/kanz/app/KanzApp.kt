package com.kanz.app

import android.app.Application
import android.util.Log
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import java.io.File

class KanzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AeadConfig.register()
        StreamingAeadConfig.register()
        installCrashRecorder()
    }

    /**
     * Keeps the last crash on disk so the next start can show it with a copy button.
     * Without this a crash on a phone leaves nothing to fix.
     */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(filesDir, CRASH_FILE).writeText(Log.getStackTraceString(error))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}
