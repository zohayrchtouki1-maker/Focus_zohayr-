package com.example

import android.app.Application
import com.example.cloud.FirebaseAuthHelper

class FocusTodoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseAuthHelper.ensureFirebaseInitialized(this)
    }
}
