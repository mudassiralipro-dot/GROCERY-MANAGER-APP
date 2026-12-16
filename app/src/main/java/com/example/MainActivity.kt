package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.FirebaseSafety
import com.example.ui.GroceryApp
import com.example.ui.components.StartupErrorScreen
import com.example.ui.theme.GroceryManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            enableEdgeToEdge()
        } catch (t: Throwable) {
            Log.w(TAG, "enableEdgeToEdge failed; continuing with default window setup", t)
        }

        val initialStartupError = try {
            if (!FirebaseSafety.ensureFirebaseInitialized(applicationContext)) {
                FirebaseSafety.lastInitError
            } else {
                null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Unexpected error checking Firebase startup state", t)
            t.localizedMessage ?: t::class.java.simpleName
        }

        setContent {
            GroceryManagerTheme {
                var startupError by remember { mutableStateOf(initialStartupError) }
                var retryToken by remember { mutableIntStateOf(0) }

                if (startupError != null) {
                    StartupErrorScreen(
                        title = "Unable to start Grocery Manager",
                        message = startupError
                            ?: "A required cloud service could not initialize on this device.",
                        details = FirebaseSafety.lastInitError,
                        hints = listOf(
                            "Ensure app/google-services.json is included when building this APK.",
                            "Confirm your device has Google Play services installed and updated.",
                            "Check your internet connection and tap Try Again.",
                        ),
                        onRetry = {
                            val ready = FirebaseSafety.ensureFirebaseInitialized(applicationContext)
                            if (ready) {
                                startupError = null
                                retryToken++
                            } else {
                                startupError = FirebaseSafety.lastInitError
                                    ?: "Firebase is still unavailable. Check the APK configuration."
                            }
                        },
                    )
                } else {
                    GroceryApp(retryToken = retryToken)
                }
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
