package com.example.xavier

import android.app.Application
import com.example.xavier.data.DependencyProvider

class XavierApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Pre-initialize ModelManager to restore downloaded models on startup
        DependencyProvider.getModelManager(this)
    }
}
