package com.droid.ringcut

import android.app.Application
import com.droid.ringcut.di.appModules
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class RingCutApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@RingCutApp)
            modules(appModules)
        }
    }
}
