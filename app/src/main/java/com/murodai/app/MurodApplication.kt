package com.murodai.app

import android.app.Application

class MurodApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        com.murodai.app.buildx.telemetry.CrashRecorder.install(this)
        graph = AppGraph(this)
        graph.start()
    }
}
