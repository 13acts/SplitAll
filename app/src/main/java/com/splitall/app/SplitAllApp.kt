package com.splitall.app

import android.app.Application
import com.splitall.app.di.AppContainer

class SplitAllApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
