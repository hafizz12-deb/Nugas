package com.example.ai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
var lastFirebaseInitError: String? = null
    private set

@Volatile
var lastAppCheckConfigWarning: String? = null
    private set

data class FormattedAiError(
    val message: String,
    val copyValue: String? = null,
    val copyLabel: String? = null,
)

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

/**
 * Returns the uppercase colon-delimited SHA-256 fingerprint of the APK's active signing certificate.
 */
@Suppress("DEPRECATION")
fun getSigningCertSha256(context: Context): String? {
    val appContext = context.applicationContext ?: context
    return runCatching {
        val pm = appContext.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                appContext.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}

/**
 * Fetches the non-forced App Check token result to expose the underlying provider error
 * (when FirebaseAppCheck wraps a local reCAPTCHA / attestation error into a dummy token).
 */
suspend fun getAppCheckDiagnosticDetail(context: Context): String? {
    val appContext = context.applicationContext ?: context
    if (!ensureFirebaseInitialized(appContext)) {
        return lastFirebaseInitError
    }
    lastAppCheckConfigWarning?.let { return it }

    return withTimeoutOrNull(2_500L) {
        suspendCancellableCoroutine { continuation ->
            runCatching {
                FirebaseAppCheck.getInstance().getAppCheckToken(false)
                    .addOnCompleteListener { task ->
                        if (!continuation.isActive) return@addOnCompleteListener
                        val detail = if (!task.isSuccessful) {
                            task.exception?.localizedMessage?.trim()?.takeIf { it.isNotEmpty() }
                        } else {
                            null
                        }
                        continuation.resume(detail)
                    }
            }.onFailure { err ->
                if (continuation.isActive) {
                    continuation.resume(err.localizedMessage?.trim()?.takeIf { it.isNotEmpty() })
                }
            }
        }
    }
}

fun formatAppCheckFailureMessage(
    isDebugBuild: Boolean,
    rawError: String,
    debugToken: String?,
    signingSha256: String?,
    diagnosticDetail: String?,
): FormattedAiError {
    val cleanRaw = rawError.trim()
    val cleanDetail = diagnosticDetail?.trim()?.takeIf {
        it.isNotEmpty() && !it.equals(cleanRaw, ignoreCase = true)
    }

    if (isDebugBuild) {
        val msg = if (!debugToken.isNullOrBlank()) {
            buildString {
                append("Verifikasi Firebase App Check ditolak (403). Salin token debug di bawah lalu daftarkan di Firebase Console (App Check → Apps → com.aistudio.jejak.krmvpt → Manage debug tokens), atau uji AI lewat pratinjau AI Studio.")
                if (cleanDetail != null) append("\nDetail: $cleanDetail")
            }
        } else {
            buildString {
                append("Verifikasi Firebase App Check ditolak (403). Pada APK debug, daftarkan token debug App Check di Firebase Console atau uji fitur AI lewat preview AI Studio.")
                if (cleanDetail != null) append("\nDetail: $cleanDetail")
                else if (cleanRaw.isNotEmpty()) append(" ($cleanRaw)")
            }
        }
        return FormattedAiError(
            message = msg,
            copyValue = debugToken?.takeIf { it.isNotBlank() },
            copyLabel = if (!debugToken.isNullOrBlank()) "Salin token debug" else null,
        )
    }

    val msg = buildString {
        append("Verifikasi Firebase App Check ditolak (403) pada APK rilis.")
        append(" Untuk APK rilis yang dipasang langsung (sideload) dari GitHub Actions, reCAPTCHA Enterprise memeriksa sertifikat penandatangan (SHA-256) APK.")
        append(" Pastikan GitHub Actions memakai keystore tetap (Secrets RELEASE_KEYSTORE_BASE64, RELEASE_STORE_PASSWORD, RELEASE_KEY_PASSWORD) dan SHA-256 sertifikat rilis didaftarkan di Google Cloud (reCAPTCHA Enterprise) serta Firebase Console (Project Settings → Your apps & App Check) untuk com.aistudio.jejak.krmvpt.")
        if (cleanDetail != null) {
            append("\nDetail App Check: $cleanDetail")
        } else if (cleanRaw.isNotEmpty()) {
            append(" ($cleanRaw)")
        }
    }
    return FormattedAiError(
        message = msg,
        copyValue = signingSha256?.takeIf { it.isNotBlank() },
        copyLabel = if (!signingSha256.isNullOrBlank()) "Salin SHA-256 APK" else null,
    )
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        if (!ensureFirebaseInitialized(appContext)) {
            return
        }
        lastAppCheckConfigWarning = null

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
                if (siteKey.isNotBlank() && !siteKey.contains("pending-publish", ignoreCase = true)) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    lastAppCheckConfigWarning = "Resource recaptcha_site_key kosong atau belum dipublikasikan."
                    Log.e(TAG, "recaptcha_site_key resource string is blank or pending.")
                }
            } else {
                lastAppCheckConfigWarning = "Resource recaptcha_site_key tidak ditemukan pada APK rilis."
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        lastFirebaseInitError = e.localizedMessage
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
