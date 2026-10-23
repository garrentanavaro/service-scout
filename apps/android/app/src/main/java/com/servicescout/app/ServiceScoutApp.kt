package com.servicescout.app

import android.app.Application
import com.servicescout.app.ui.util.AppText
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ServiceScoutApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Error messages built in ViewModels come from strings.xml too
        AppText.init(resources)
    }
}
