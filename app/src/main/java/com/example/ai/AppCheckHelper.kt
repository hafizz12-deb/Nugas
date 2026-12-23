package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
var lastFirebaseInitError: String? = null
    private set

/**
 * Ensures the default [FirebaseApp] is initialized safely without crashing if
 * google-services.json was omitted during an external CI build.
 */
fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return try {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            lastFirebaseInitError = null
            return true
        }
        val initialized = FirebaseApp.initializeApp(appContext)
        if (initialized != null || FirebaseApp.getApps(appContext).isNotEmpty()) {
            lastFirebaseInitError = null
            true
        } else {
            val googleAppIdRes = appContext.resources.getIdentifier(
                "google_app_id",
                "string",
                appContext.packageName,
            )
            lastFirebaseInitError = if (googleAppIdRes == 0) {
                "Fitur AI belum bisa berjalan karena konfigurasi Firebase (app/google-services.json) tidak ikut terpasang saat APK dibangun. Pastikan file app/google-services.json ada di repositori GitHub lalu bangun ulang APK."
            } else {
                "Firebase gagal diinisialisasi di perangkat ini. Coba tutup lalu buka ulang aplikasi."
            }
            Log.e(TAG, lastFirebaseInitError ?: "FirebaseApp.initializeApp returned null")
            false
        }
    } catch (e: Exception) {
        lastFirebaseInitError = "Firebase gagal diinisialisasi: ${e.localizedMessage ?: "kesalahan tidak diketahui"}"
        Log.e(TAG, "Failed to initialize FirebaseApp", e)
        false
    }
}

/**
 * Returns the persisted App Check debug secret in debug builds so users testing
 * GitHub Actions debug APKs on personal phones can copy & register it in Firebase Console.
 */
fun getDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    val appContext = context.applicationContext ?: context
    return runCatching {
        if (!ensureFirebaseInitialized(appContext)) return null
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = appContext.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE,
        )
        prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        if (!ensureFirebaseInitialized(appContext)) {
            return
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() ensures the debug secret is persisted before provider init.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from launch Intent.")
            } else if (prefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()) {
                // Pre-generate and persist a UUID so the app can display it for copying on 403.
                val generated = UUID.randomUUID().toString()
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, generated)
                    .commit()
                Log.w(TAG, "No debug token in Intent extra; generated local debug secret.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName,
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        lastFirebaseInitError = e.localizedMessage
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
