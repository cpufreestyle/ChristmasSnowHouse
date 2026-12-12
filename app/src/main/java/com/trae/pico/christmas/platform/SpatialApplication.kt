package com.trae.pico.christmas.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.trae.pico.christmas.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
