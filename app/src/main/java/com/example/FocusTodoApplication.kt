package com.example

import android.app.Application
import android.util.Log
import com.example.cloud.FirebaseAuthHelper

class FocusTodoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val ok = FirebaseAuthHelper.ensureFirebaseInitialized(this)
        if (!ok) {
            Log.w(
                "FocusTodoApplication",
                "Firebase initialization deferred/unavailable: ${FirebaseAuthHelper.getLastInitFailureReason()}"
            )
        }
    }
}
