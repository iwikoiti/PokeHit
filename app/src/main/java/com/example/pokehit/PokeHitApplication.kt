package com.example.pokehit

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PokeHitApplication : Application() {

    override fun onCreate() {
        super.onCreate()
    }
}