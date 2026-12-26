package com.tubeforge.studio

import android.app.Application
import com.tubeforge.studio.service.DownloadCoordinator

class TubeForgeApp : Application() {
    lateinit var coordinator: DownloadCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        coordinator = DownloadCoordinator(this)
    }
}
