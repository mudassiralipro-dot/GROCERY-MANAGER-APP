package com.example

import android.app.Application
import android.util.Log
import com.example.data.FirebaseSafety

class GroceryApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val initialized = FirebaseSafety.ensureFirebaseInitialized(this)
        if (!initialized) {
            Log.e(
                TAG,
                "App started without active Firebase config: ${FirebaseSafety.lastInitError}",
            )
        }
    }

    companion object {
        private const val TAG = "GroceryApplication"
    }
}
