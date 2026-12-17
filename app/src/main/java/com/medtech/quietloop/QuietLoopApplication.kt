package com.medtech.quietloop

import android.app.Application
import com.google.android.gms.ads.MobileAds
import com.medtech.quietloop.data.repository.SettingsRepository

class QuietLoopApplication : Application() {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        MobileAds.initialize(this)
    }
}
