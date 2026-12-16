package com.example.data

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Guards Firebase, Firestore, and Credential Manager initialization so missing
 * config files (for example google-services.json omitted from an external APK
 * build) or device-level Play Services issues never crash the app on startup.
 */
object FirebaseSafety {
    private const val TAG = "FirebaseSafety"

    @Volatile
    var lastInitError: String? = null
        private set

    fun ensureFirebaseInitialized(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                lastInitError = null
                return true
            }
            val app = FirebaseApp.initializeApp(appContext)
            if (app != null && FirebaseApp.getApps(appContext).isNotEmpty()) {
                lastInitError = null
                true
            } else {
                lastInitError = buildMissingConfigMessage(appContext)
                Log.e(TAG, lastInitError ?: "Firebase initialization returned null.")
                false
            }
        } catch (t: Throwable) {
            rethrowFatalJvmError(t)
            lastInitError = formatInitError(t)
            Log.e(TAG, "FirebaseApp initialization failed", t)
            false
        }
    }

    fun safeAuth(context: Context): FirebaseAuth? {
        if (!ensureFirebaseInitialized(context)) return null
        return try {
            Firebase.auth
        } catch (t: Throwable) {
            rethrowFatalJvmError(t)
            lastInitError = formatInitError(t)
            Log.e(TAG, "FirebaseAuth initialization failed", t)
            null
        }
    }

    @Suppress("DiscouragedApi")
    fun resolveDatabaseId(context: Context): String? {
        return try {
            val resId = context.resources.getIdentifier(
                "firestore_database_id",
                "string",
                context.packageName,
            )
            if (resId != 0) {
                context.getString(resId).trim().takeIf { it.isNotEmpty() }
            } else {
                context.getString(R.string.firestore_database_id).trim().takeIf { it.isNotEmpty() }
            }
        } catch (t: Throwable) {
            rethrowFatalJvmError(t)
            Log.w(TAG, "Could not resolve firestore_database_id", t)
            null
        }
    }

    fun safeFirestore(context: Context, databaseId: String?): Result<FirebaseFirestore> {
        if (!ensureFirebaseInitialized(context)) {
            return Result.failure(
                IllegalStateException(lastInitError ?: buildMissingConfigMessage(context))
            )
        }
        return try {
            val db = if (!databaseId.isNullOrBlank()) {
                FirebaseFirestore.getInstance(databaseId)
            } else {
                FirebaseFirestore.getInstance()
            }
            Result.success(db)
        } catch (t: Throwable) {
            rethrowFatalJvmError(t)
            Log.e(TAG, "FirebaseFirestore initialization failed (db=$databaseId)", t)
            Result.failure(t)
        }
    }

    fun safeCredentialManager(context: Context): CredentialManager? {
        return try {
            CredentialManager.create(context)
        } catch (t: Throwable) {
            rethrowFatalJvmError(t)
            Log.w(TAG, "CredentialManager unavailable on this device", t)
            null
        }
    }

    @Suppress("DiscouragedApi")
    fun hasGoogleServicesConfig(context: Context): Boolean {
        return try {
            val appIdRes = context.resources.getIdentifier(
                "google_app_id",
                "string",
                context.packageName,
            )
            appIdRes != 0 && context.getString(appIdRes).isNotBlank()
        } catch (t: Throwable) {
            rethrowFatalJvmError(t)
            false
        }
    }

    private fun buildMissingConfigMessage(context: Context): String {
        return if (!hasGoogleServicesConfig(context)) {
            "Firebase configuration is missing from this APK (google-services.json was not bundled when the APK was built)."
        } else {
            "Firebase could not initialize on this device. Please verify Google Play services and try again."
        }
    }

    private fun formatInitError(t: Throwable): String {
        return t.localizedMessage?.takeIf { it.isNotBlank() }
            ?: t::class.java.simpleName
            ?: "Unexpected initialization error."
    }

    private fun rethrowFatalJvmError(t: Throwable) {
        if (t is VirtualMachineError) throw t
    }
}
