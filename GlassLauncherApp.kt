package com.glasslauncher

import android.app.Application
import com.glasslauncher.data.AppRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GlassLauncherApp : Application() {
    @Inject lateinit var apps: AppRepository

    override fun onCreate() {
        super.onCreate()
        apps.start()
    }
}
