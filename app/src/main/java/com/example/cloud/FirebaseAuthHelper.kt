package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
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
 * - Uses AndroidX CredentialManager as primary flow, with automatic fallback to Play Services
 *   `GoogleSignInClient` intent for OEM ROMs (XOS/MIUI/etc.) where Credential Provider is unavailable.
 */
object FirebaseAuthHelper {

    private const val FALLBACK_WEB_CLIENT_ID =
        "452070073350-fih6c478svgs6i9ej30s79apvekhhg79.apps.googleusercontent.com"

    fun ensureFirebaseInitialized(context: Context): Boolean {
        return try {
            val appCtx = context.applicationContext
            if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(appCtx) != null
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun resolveWebClientId(context: Context): String {
        return try {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId != 0) {
                context.getString(resId).trim().ifBlank { FALLBACK_WEB_CLIENT_ID }
            } else {
                FALLBACK_WEB_CLIENT_ID
            }
        } catch (_: Throwable) {
            FALLBACK_WEB_CLIENT_ID
        }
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
            val webClientId = resolveWebClientId(context)
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
            GoogleSignIn.getClient(context, gso).signInIntent
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun signInWithCredentialManagerOrFallback(activity: Activity): GoogleSignInOutcome {
        if (!ensureFirebaseInitialized(activity)) {
            return GoogleSignInOutcome.Failure(
                messageAr = "تعذّر تهيئة خدمة Firebase على هذا الجهاز.",
                messageEn = "Firebase service could not be initialized on this device."
            )
        }

        val webClientId = resolveWebClientId(activity)
        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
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
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: NoCredentialException) {
            val fallback = buildLegacyGoogleSignInIntent(activity)
            if (fallback != null) {
                GoogleSignInOutcome.FallbackIntentRequired(fallback)
            } else {
                GoogleSignInOutcome.Failure(
                    messageAr = "لا يوجد حساب Google مسجل على هذا الجهاز.",
                    messageEn = "No Google account found on this device."
                )
            }
        } catch (_: Throwable) {
            // Automatic fallback to Play Services GoogleSignIn intent on OEM devices
            val fallback = buildLegacyGoogleSignInIntent(activity)
            if (fallback != null) {
                GoogleSignInOutcome.FallbackIntentRequired(fallback)
            } else {
                GoogleSignInOutcome.Failure(
                    messageAr = "تعذّر فتح نافذة تسجيل الدخول بحساب Google.",
                    messageEn = "Could not launch Google Sign-In."
                )
            }
        }
    }

    suspend fun handleLegacyGoogleSignInResult(context: Context, data: Intent?): GoogleSignInOutcome {
        if (!ensureFirebaseInitialized(context)) {
            return GoogleSignInOutcome.Failure(
                messageAr = "خدمة Firebase غير مهيأة.",
                messageEn = "Firebase is not initialized."
            )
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
                    messageAr = "تعذّر تسجيل الدخول عبر Google (رمز ${e.statusCode}). تحقق من الاتصال بالإنترنت.",
                    messageEn = "Google Sign-In failed (code ${e.statusCode}). Check your internet connection."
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
            GoogleSignInOutcome.Failure(
                messageAr = "تعذّر ربط الحساب مع Firebase: ${e.localizedMessage ?: "خطأ في الشبكة"}",
                messageEn = "Failed to authenticate with Firebase: ${e.localizedMessage ?: "Network error"}"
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
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
            GoogleSignIn.getClient(context.applicationContext, gso).signOut().await()
        } catch (_: Throwable) {
        }
    }
}
