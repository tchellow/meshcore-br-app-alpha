package io.github.thatsfguy.meshcore.android

import android.app.Application
import io.github.thatsfguy.meshcore.android.storage.CrashLogs

class CAIRNApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogs.initialize(this)
    }
}
