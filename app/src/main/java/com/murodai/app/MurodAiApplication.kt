package com.murodai.app

import android.app.Application

class MurodAiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.modelManager.cleanupPartialFiles()
    }
}
