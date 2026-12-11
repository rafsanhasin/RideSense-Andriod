package com.example.ridesense

import android.app.Application
import com.example.ridesense.network.NetworkModule

class RideSenseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NetworkModule.init(this)
    }
}
