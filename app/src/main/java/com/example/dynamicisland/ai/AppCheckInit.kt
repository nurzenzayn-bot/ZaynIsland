package com.example.dynamicisland.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var isAppCheckProviderInstalled = false

/**
 * Ensures the default FirebaseApp is initialized for the current process,
 * even when an Accessibility or Overlay service wakes up before MainActivity.
 */
fun ensureFirebaseInitialized(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return try {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            true
        } else {
            val initialized = FirebaseApp.initializeApp(appContext)
            if (initialized == null) {
                Log.e(
                    TAG,
                    "FirebaseApp.initializeApp returned null — ensure app/google-services.json is included in the build."
                )
            }
            initialized != null || FirebaseApp.getApps(appContext).isNotEmpty()
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize FirebaseApp", e)
        false
    }
}

/**
 * Configures Firebase App Check before any Firebase AI Logic operation runs.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        if (!ensureFirebaseInitialized(appContext)) {
            Log.e(TAG, "Skipping App Check setup because FirebaseApp could not be initialized.")
            return
        }

        if (BuildConfig.DEBUG) {
            // Urutan prioritas: Intent extra (dari host/AI Studio) -> token tetap di BuildConfig.
            val tokenFromIntent = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val debugToken = tokenFromIntent?.takeIf { it.isNotBlank() }
                ?: BuildConfig.FIREBASE_APPCHECK_DEBUG_TOKEN.takeIf { it.isNotBlank() }

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug token configured: $debugToken")
                Log.d(
                    TAG,
                    "Pastikan token ini terdaftar di Firebase Console > App Check > Manage debug tokens."
                )
            } else {
                Log.w(TAG, "No debug token found in Intent extra or BuildConfig.")
            }

            if (!isAppCheckProviderInstalled || !debugToken.isNullOrEmpty()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                isAppCheckProviderInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
        } else if (!isAppCheckProviderInstalled) {
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    isAppCheckProviderInstalled = true
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Defensive initializer used by background Overlay / Accessibility services when invoked
 * before MainActivity has had a chance to run configureAppCheck(this, intent).
 */
fun ensureFirebaseAndAppCheck(context: Context): Boolean {
    val ready = ensureFirebaseInitialized(context)
    if (ready && !isAppCheckProviderInstalled) {
        configureAppCheck(context, null)
    }
    return ready
}
