package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

sealed class GoogleSignInOutcome {
    data class Success(val profile: CloudUserProfile) : GoogleSignInOutcome()
    data object Cancelled : GoogleSignInOutcome()
    data class FallbackIntentRequired(val signInIntent: Intent) : GoogleSignInOutcome()
    data class Failure(val messageAr: String, val messageEn: String) : GoogleSignInOutcome()
}

/**
 * Safe, Crash-Free Firebase Authentication & Google Sign-In Helper.
 *
 * - Supports Guest/Offline mode seamlessly: if Firebase is unconfigured in unit tests or the user
 *   never signs in, every method degrades gracefully without throwing uncaught exceptions.
 * - Initializes Firebase safely using default `FirebaseApp.initializeApp(context)` plus an explicit
 *   resource-lookup `FirebaseOptions` fallback (protecting against namespace/applicationId mismatches).
 * - Captures exact technical initialization failure reasons for transparent diagnostics.
 * - Uses AndroidX CredentialManager (`GetSignInWithGoogleOption`) as primary flow, with automatic
 *   fallback to Play Services `GoogleSignInClient` intent for OEM ROMs where Credential Provider is unavailable.
 */
object FirebaseAuthHelper {

    private const val TAG = "FirebaseAuthHelper"
    private const val APP_NAMESPACE_PACKAGE = "com.example"

    @Volatile
    private var lastInitFailureReason: String? = null

    fun getLastInitFailureReason(): String? = lastInitFailureReason

    private fun lookupStringResource(context: Context, name: String): String? {
        val candidatePackages = listOf(context.packageName, APP_NAMESPACE_PACKAGE).distinct()
        for (pkg in candidatePackages) {
            try {
                val resId = context.resources.getIdentifier(name, "string", pkg)
                if (resId != 0) {
                    val value = context.getString(resId).trim()
                    if (value.isNotEmpty()) return value
                }
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun buildFirebaseOptionsFromResources(context: Context): FirebaseOptions? {
        val appId = lookupStringResource(context, "google_app_id") ?: return null
        val apiKey = lookupStringResource(context, "google_api_key") ?: return null
        val builder = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)

        lookupStringResource(context, "project_id")?.let { builder.setProjectId(it) }
        lookupStringResource(context, "gcm_defaultSenderId")?.let { builder.setGcmSenderId(it) }
        lookupStringResource(context, "google_storage_bucket")?.let { builder.setStorageBucket(it) }
        lookupStringResource(context, "firebase_database_url")?.let { builder.setDatabaseUrl(it) }
        return builder.build()
    }

    fun ensureFirebaseInitialized(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        return try {
            // 1. Check if default FirebaseApp is already initialized
            if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
                lastInitFailureReason = null
                return true
            }

            // 2. Standard initialization via google-services generated resources
            val defaultApp = try {
                FirebaseApp.initializeApp(appCtx)
            } catch (e: Throwable) {
                Log.w(TAG, "Default FirebaseApp.initializeApp(context) threw: ${e.message}", e)
                null
            }
            if (defaultApp != null || FirebaseApp.getApps(appCtx).isNotEmpty()) {
                lastInitFailureReason = null
                return true
            }

            // 3. Explicit resource lookup fallback (handles namespace vs applicationId resource resolution quirks)
            val manualOptions = buildFirebaseOptionsFromResources(appCtx)
            if (manualOptions != null) {
                try {
                    val manualApp = FirebaseApp.initializeApp(appCtx, manualOptions)
                    if (manualApp != null || FirebaseApp.getApps(appCtx).isNotEmpty()) {
                        lastInitFailureReason = null
                        return true
                    }
                } catch (e: IllegalStateException) {
                    // Already initialized concurrently on another thread
                    if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
                        lastInitFailureReason = null
                        return true
                    }
                    lastInitFailureReason = "FirebaseApp init conflict: ${e.localizedMessage ?: e.message}"
                    Log.e(TAG, lastInitFailureReason!!, e)
                    return false
                } catch (e: Throwable) {
                    lastInitFailureReason = "FirebaseOptions init failed (${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message})"
                    Log.e(TAG, lastInitFailureReason!!, e)
                    return false
                }
            }

            // 4. Diagnose exact missing resource or Play Services reason
            val hasAppId = lookupStringResource(appCtx, "google_app_id") != null
            val hasApiKey = lookupStringResource(appCtx, "google_api_key") != null
            val gmsStatus = try {
                GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appCtx)
            } catch (_: Throwable) {
                -1
            }

            val reason = when {
                !hasAppId && !hasApiKey ->
                    "Missing google-services.json resources (google_app_id & google_api_key not found in APK for ${appCtx.packageName})"
                !hasAppId ->
                    "Missing google_app_id resource in APK (check app/google-services.json)"
                !hasApiKey ->
                    "Missing google_api_key resource in APK (check app/google-services.json)"
                gmsStatus != ConnectionResult.SUCCESS && gmsStatus >= 0 ->
                    "Default FirebaseApp not initialized; Google Play Services status=$gmsStatus"
                else ->
                    "Default FirebaseApp not initialized (FirebaseOptions returned null)"
            }
            lastInitFailureReason = reason
            Log.e(TAG, "Firebase initialization failed: $reason")
            false
        } catch (e: Throwable) {
            val reason = "${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message ?: "Unknown Firebase init error"}"
            lastInitFailureReason = reason
            Log.e(TAG, "Unexpected Firebase initialization exception: $reason", e)
            false
        }
    }

    fun resolveWebClientId(context: Context): String? {
        return lookupStringResource(context, "default_web_client_id")
    }

    fun getCurrentUserProfile(context: Context): CloudUserProfile? {
        if (!ensureFirebaseInitialized(context)) return null
        return try {
            FirebaseAuth.getInstance().currentUser?.toCloudProfile()
        } catch (_: Throwable) {
            null
        }
    }

    private fun FirebaseUser.toCloudProfile(): CloudUserProfile = CloudUserProfile(
        uid = uid,
        email = email?.trim()?.takeIf { it.isNotEmpty() },
        displayName = displayName?.trim()?.takeIf { it.isNotEmpty() },
        photoUrl = photoUrl?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    )

    fun buildLegacyGoogleSignInIntent(context: Context): Intent? {
        return try {
            val webClientId = resolveWebClientId(context) ?: return null
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
            GoogleSignIn.getClient(context, gso).signInIntent
        } catch (_: Throwable) {
            null
        }
    }

    private fun buildInitFailureOutcome(): GoogleSignInOutcome.Failure {
        val reason = lastInitFailureReason
        val suffix = if (!reason.isNullOrBlank()) "\n($reason)" else ""
        return GoogleSignInOutcome.Failure(
            messageAr = "تعذّر تهيئة خدمة Firebase على هذا الجهاز.$suffix",
            messageEn = "Firebase service could not be initialized on this device.$suffix"
        )
    }

    suspend fun signInWithCredentialManagerOrFallback(activity: Activity): GoogleSignInOutcome {
        if (!ensureFirebaseInitialized(activity)) {
            return buildInitFailureOutcome()
        }

        val webClientId = resolveWebClientId(activity)
        if (webClientId.isNullOrBlank()) {
            val reason = "Missing default_web_client_id in APK resources (check OAuth Web Client in app/google-services.json)"
            Log.e(TAG, reason)
            return GoogleSignInOutcome.Failure(
                messageAr = "تعذّر تهيئة تسجيل الدخول عبر Google.\n($reason)",
                messageEn = "Google Sign-In is not configured. ($reason)"
            )
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activity
            )
            val credential = result.credential
            val idToken = when {
                credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
                    GoogleIdTokenCredential.createFrom(credential.data).idToken
                }
                else -> null
            }

            if (idToken.isNullOrBlank()) {
                val fallback = buildLegacyGoogleSignInIntent(activity)
                if (fallback != null) {
                    GoogleSignInOutcome.FallbackIntentRequired(fallback)
                } else {
                    GoogleSignInOutcome.Failure(
                        messageAr = "لم يتم استلام رمز تعريف صالح من Google.",
                        messageEn = "Did not receive a valid Google ID token."
                    )
                }
            } else {
                exchangeGoogleIdTokenWithFirebase(idToken)
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Credential Manager Google Sign-In", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "NoCredentialException from Credential Manager, trying legacy GoogleSignIn fallback", e)
            val fallback = buildLegacyGoogleSignInIntent(activity)
            if (fallback != null) {
                GoogleSignInOutcome.FallbackIntentRequired(fallback)
            } else {
                GoogleSignInOutcome.Failure(
                    messageAr = "لا يوجد حساب Google مسجل على هذا الجهاز.",
                    messageEn = "No Google account found on this device."
                )
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Credential Manager sign-in failed (${e.javaClass.simpleName}: ${e.message}), trying fallback", e)
            // Automatic fallback to Play Services GoogleSignIn intent on OEM devices
            val fallback = buildLegacyGoogleSignInIntent(activity)
            if (fallback != null) {
                GoogleSignInOutcome.FallbackIntentRequired(fallback)
            } else {
                val detail = "${e.javaClass.simpleName}: ${e.localizedMessage ?: e.message ?: "unknown"}"
                GoogleSignInOutcome.Failure(
                    messageAr = "تعذّر فتح نافذة تسجيل الدخول بحساب Google.\n($detail)",
                    messageEn = "Could not launch Google Sign-In. ($detail)"
                )
            }
        }
    }

    suspend fun handleLegacyGoogleSignInResult(context: Context, data: Intent?): GoogleSignInOutcome {
        if (!ensureFirebaseInitialized(context)) {
            return buildInitFailureOutcome()
        }
        return try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken: String = account?.idToken?.trim().orEmpty()
            if (idToken.isEmpty()) {
                GoogleSignInOutcome.Failure(
                    messageAr = "تعذّر الحصول على رمز المصادقة من Google.",
                    messageEn = "Failed to obtain Google authentication token."
                )
            } else {
                exchangeGoogleIdTokenWithFirebase(idToken)
            }
        } catch (e: ApiException) {
            // 12501 = SIGN_IN_CANCELLED, 16 = CANCELED
            if (e.statusCode == 12501 || e.statusCode == 16) {
                GoogleSignInOutcome.Cancelled
            } else {
                GoogleSignInOutcome.Failure(
                    messageAr = "تعذّر تسجيل الدخول عبر Google (رمز ${e.statusCode}). تحقق من SHA-1 أو الاتصال بالإنترنت.",
                    messageEn = "Google Sign-In failed (code ${e.statusCode}). Verify SHA-1 fingerprint and internet connection."
                )
            }
        } catch (e: Throwable) {
            GoogleSignInOutcome.Failure(
                messageAr = e.localizedMessage ?: "حدث خطأ أثناء تسجيل الدخول.",
                messageEn = e.localizedMessage ?: "Sign-in error occurred."
            )
        }
    }

    private suspend fun exchangeGoogleIdTokenWithFirebase(idToken: String): GoogleSignInOutcome {
        return try {
            val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await()
            val user = authResult.user ?: FirebaseAuth.getInstance().currentUser
            if (user != null) {
                GoogleSignInOutcome.Success(user.toCloudProfile())
            } else {
                GoogleSignInOutcome.Failure(
                    messageAr = "اكتملت المصادقة ولكن لم يتم العثور على بيانات الحساب.",
                    messageEn = "Authentication succeeded but user profile was missing."
                )
            }
        } catch (e: Throwable) {
            val detail = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
            GoogleSignInOutcome.Failure(
                messageAr = "تعذّر ربط الحساب مع Firebase: $detail",
                messageEn = "Failed to authenticate with Firebase: $detail"
            )
        }
    }

    suspend fun signOut(context: Context) {
        try {
            if (ensureFirebaseInitialized(context)) {
                FirebaseAuth.getInstance().signOut()
            }
        } catch (_: Throwable) {
        }
        try {
            val credentialManager = CredentialManager.create(context.applicationContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Throwable) {
        }
        try {
            val webClientId = resolveWebClientId(context)
            if (!webClientId.isNullOrBlank()) {
                val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(webClientId)
                    .requestEmail()
                    .build()
                GoogleSignIn.getClient(context.applicationContext, gso).signOut().await()
            }
        } catch (_: Throwable) {
        }
    }
}
