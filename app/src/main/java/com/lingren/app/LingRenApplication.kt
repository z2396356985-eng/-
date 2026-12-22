package com.lingren.app

import android.app.Application
import android.content.Context

class LingRenApplication : Application() {
    override fun attachBaseContext(base: Context) {
        CrashReportStore.install(base)
        super.attachBaseContext(base)
    }

    override fun onCreate() {
        super.onCreate()
        com.lingren.app.engine.LingRenEngine.bindAppContext(this)
    }
}
