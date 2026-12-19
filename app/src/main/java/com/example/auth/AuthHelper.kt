package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveDefaultWebClientId(context: Context): String? =
    runCatching {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) {
            null
        } else {
            context.getString(resId).takeIf { it.isNotBlank() }
        }
    }.getOrNull()

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String? = try {
    val pm = context.packageManager
    val pkg = context.packageName
    val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        info.signingInfo?.apkContentsSigners
    } else {
        pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
    }
    val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
    val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
    digest.joinToString(":") { "%02X".format(it) }
} catch (_: Exception) {
    null
}

fun isFirebaseAvailable(context: Context): Boolean = try {
    FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
} catch (_: Exception) {
    false
}

fun safeFirebaseAuth(context: Context): FirebaseAuth? {
    if (!isFirebaseAvailable(context)) return null
    return try {
        Firebase.auth
    } catch (_: Exception) {
        null
    }
}

fun safeCurrentUser(context: Context): FirebaseUser? = safeFirebaseAuth(context)?.currentUser

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    val auth = safeFirebaseAuth(context) ?: run {
        onUnauthenticated()
        return null
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun shouldFallbackToGoogleWebOAuth(errorMessage: String?): Boolean {
    val msg = errorMessage.orEmpty()
    if (msg.isBlank()) return false
    return msg.contains("28444") ||
        msg.contains("28436") ||
        msg.contains("28404") ||
        msg.contains("28405") ||
        msg.contains("12500") ||
        msg.contains("[10]") ||
        msg.contains("[16]") ||
        msg.contains("developer", ignoreCase = true) ||
        msg.contains("blocked", ignoreCase = true) ||
        msg.contains("whitelist", ignoreCase = true) ||
        msg.contains("signature", ignoreCase = true) ||
        msg.contains("fingerprint", ignoreCase = true) ||
        msg.contains("provider", ignoreCase = true) ||
        msg.contains("no credential", ignoreCase = true) ||
        msg.contains("not available", ignoreCase = true) ||
        msg.contains("reauth", ignoreCase = true) ||
        msg.contains("mismatched", ignoreCase = true) ||
        msg.contains("configuration", ignoreCase = true) ||
        msg.contains("sha", ignoreCase = true) ||
        msg.contains("interrupt", ignoreCase = true)
}

private suspend fun signInWithGoogleWebOAuth(
    activity: Activity,
    auth: FirebaseAuth
) {
    val pending = auth.pendingAuthResult
    if (pending != null) {
        try {
            pending.await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Clear/ignore stale failed pending OAuth result and start fresh browser flow
        }
        if (auth.currentUser != null) return
    }
    val provider = OAuthProvider.newBuilder("google.com", auth).apply {
        setScopes(listOf("email", "profile"))
        addCustomParameter("prompt", "select_account")
    }.build()
    auth.startActivityForSignInWithProvider(activity, provider).await()
}

private fun mapGoogleAuthError(context: Context, e: Exception): String {
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val rawMsg = e.message.orEmpty()
    val sha1 = getAppSigningSha1(context)
    return when {
        authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            rawMsg.contains("operation-not-allowed", ignoreCase = true) ||
            rawMsg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ->
            "تسجيل الدخول عبر Google غير مفعّل في مشروع Firebase. فعّل مزوّد Google من Firebase Console → Authentication → Sign-in method."
        authCode == "ERROR_NETWORK_REQUEST_FAILED" ||
            rawMsg.contains("network", ignoreCase = true) ->
            "تعذر الاتصال بالإنترنت لإتمام تسجيل الدخول عبر Google. تحقق من اتصالك وأعد المحاولة."
        authCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ||
            rawMsg.contains("account-exists-with-different-credential", ignoreCase = true) ->
            "هذا البريد الإلكتروني مسجّل مسبقاً بطريقة دخول أخرى. سجّل الدخول بالطريقة السابقة أولاً."
        authCode == "ERROR_WEB_CONTEXT_CANCELED" ||
            authCode == "ERROR_USER_CANCELLED" ||
            rawMsg.contains("canceled", ignoreCase = true) ||
            rawMsg.contains("cancelled", ignoreCase = true) ->
            "تم إلغاء نافذة تسجيل الدخول عبر Google. يمكنك المحاولة مجدداً أو استخدام الدخول العادي (متصل بـ WebSocket)."
        authCode == "ERROR_WEB_CONTEXT_ALREADY_PRESENTED" ->
            "نافذة تسجيل الدخول مفتوحة بالفعل، يرجى إتمامها أولاً."
        rawMsg.contains("ActivityNotFoundException", ignoreCase = true) ||
            rawMsg.contains("browser", ignoreCase = true) ->
            "لم يتم العثور على متصفح لإتمام تسجيل الدخول عبر Google. ثبّت Chrome وأعد المحاولة."
        rawMsg.contains("28444") ||
            rawMsg.contains("28436") ||
            rawMsg.contains("[10]") ||
            rawMsg.contains("developer", ignoreCase = true) ||
            rawMsg.contains("whitelist", ignoreCase = true) ||
            rawMsg.contains("signature", ignoreCase = true) -> {
            val shaNote = if (!sha1.isNullOrBlank()) "\nبصمة هذا البناء SHA-1: $sha1" else ""
            "توقيع APK/AAB الجديد يختلف عن SHA-1 المسجل في Firebase. أضف البصمة في Firebase Console أو اضغط «دخول Google عبر المتصفح».$shaNote"
        }
        else -> e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "تعذر إتمام تسجيل الدخول عبر Google حالياً. جرّب زر «دخول Google عبر المتصفح» بالأسفل."
    }
}

fun onGoogleWebOAuthClicked(
    context: Context,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    pendingAutoSignInJob: Job? = null
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError("خدمة المصادقة السحابية غير متاحة في هذه النسخة، يمكنك استخدام الدخول العادي عبر WebSocket.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح المتصفح لتسجيل الدخول من هذا السياق")
        return
    }
    scope.launch {
        try {
            pendingAutoSignInJob?.cancelAndJoin()
            signInWithGoogleWebOAuth(activity, auth)
            if (auth.currentUser != null) {
                onAuthSuccess()
            } else {
                onAuthError("لم يكتمل تسجيل الدخول عبر Google، أعد المحاولة.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            val rawMsg = e.message.orEmpty()
            if (authCode == "ERROR_WEB_CONTEXT_CANCELED" ||
                authCode == "ERROR_USER_CANCELLED" ||
                rawMsg.contains("canceled", ignoreCase = true) ||
                rawMsg.contains("cancelled", ignoreCase = true)
            ) {
                onAuthCancelled()
            } else {
                Log.e("Auth", "Direct Google Web OAuth failed", e)
                onAuthError(mapGoogleAuthError(context, e))
            }
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {},
    pendingAutoSignInJob: Job? = null
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError("خدمة المصادقة السحابية غير متاحة في هذه النسخة، يمكنك استخدام الدخول العادي عبر WebSocket.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح نافذة تسجيل الدخول من هذا السياق")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    scope.launch {
        try {
            pendingAutoSignInJob?.cancelAndJoin()
            // Check if a previous Google Web OAuth attempt already completed
            auth.pendingAuthResult?.let { pending ->
                try {
                    pending.await()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Ignore stale failed pending attempt
                }
                if (auth.currentUser != null) {
                    onAuthSuccess()
                    return@launch
                }
            }
            // If default_web_client_id is absent (e.g., CI build without google-services.json), use Web OAuth directly
            if (clientId.isNullOrBlank()) {
                Log.w("Auth", "default_web_client_id missing; using Firebase Google Web OAuth directly")
                signInWithGoogleWebOAuth(activity, auth)
                if (auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("لم يكتمل تسجيل الدخول عبر Google، أعد المحاولة.")
                }
                return@launch
            }
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val cred = try {
                credentialManager.getCredential(activity, request).credential
            } catch (noCred: NoCredentialException) {
                Log.w("Auth", "GetSignInWithGoogleOption returned NoCredentialException; trying GetGoogleIdOption fallback", noCred)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                if (auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("تعذر تثبيت جلسة Google، أعد المحاولة.")
                }
            } else {
                Log.w("Auth", "Unexpected credential type; attempting Firebase Google Web OAuth fallback")
                signInWithGoogleWebOAuth(activity, auth)
                if (auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("لم يكتمل تسجيل الدخول عبر Google، أعد المحاولة.")
                }
            }
        } catch (e: GetCredentialCancellationException) {
            val detail = e.message.orEmpty()
            Log.w("Auth", "Google Sign-In cancelled/config issue: $detail", e)
            if (shouldFallbackToGoogleWebOAuth(detail)) {
                try {
                    Log.i("Auth", "Retrying Google Sign-In via Firebase Web OAuth fallback")
                    signInWithGoogleWebOAuth(activity, auth)
                    if (auth.currentUser != null) {
                        onAuthSuccess()
                    } else {
                        onAuthError("لم يكتمل تسجيل الدخول عبر Google، جرّب زر المتصفح.")
                    }
                } catch (webEx: CancellationException) {
                    throw webEx
                } catch (webEx: Exception) {
                    Log.e("Auth", "Google Web OAuth fallback failed", webEx)
                    onAuthError(mapGoogleAuthError(context, webEx))
                }
            } else {
                onAuthCancelled("تم إغلاق نافذة Google (قد يكون بسبب اختلاف بصمة SHA-1 عند بناء APK/AAB). جرّب «دخول Google عبر المتصفح» أو انسخ SHA-1.")
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials in CredentialManager; trying Firebase Web OAuth fallback", e)
            try {
                signInWithGoogleWebOAuth(activity, auth)
                if (auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("لم يكتمل تسجيل الدخول عبر Google، أعد المحاولة.")
                }
            } catch (webEx: CancellationException) {
                throw webEx
            } catch (webEx: Exception) {
                Log.e("Auth", "Google Web OAuth fallback failed after NoCredentialException", webEx)
                onAuthError(mapGoogleAuthError(context, webEx))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            Log.w("Auth", "GetCredentialException (${e.type}): ${e.message}; trying Firebase Web OAuth fallback", e)
            try {
                signInWithGoogleWebOAuth(activity, auth)
                if (auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("لم يكتمل تسجيل الدخول عبر Google، أعد المحاولة.")
                }
            } catch (webEx: CancellationException) {
                throw webEx
            } catch (webEx: Exception) {
                Log.e("Auth", "Google Web OAuth fallback failed after GetCredentialException", webEx)
                onAuthError(mapGoogleAuthError(context, webEx))
            }
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(mapGoogleAuthError(context, e))
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeAuthSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeAuthSignOut()
            } catch (e: Exception) {
                Log.w("Auth", "Pre-signout cleanup warning: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    FirebaseApp.getInstance()
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w("Auth", "Firebase signOut skipped: ${e.message}")
                }
                onSignOutComplete()
            }
        }
    }
}

sealed interface PhoneVerificationResult {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken?
    ) : PhoneVerificationResult

    data class AutoVerified(val credential: PhoneAuthCredential) : PhoneVerificationResult

    data class Error(val message: String) : PhoneVerificationResult
}

fun normalizePhoneToE164(countryCode: String, rawPhone: String): String {
    val latinDigits = buildString {
        rawPhone.trim().forEach { ch ->
            val mapped = when (ch) {
                in '٠'..'٩' -> ('0' + (ch - '٠'))
                in '۰'..'۹' -> ('0' + (ch - '۰'))
                else -> ch
            }
            append(mapped)
        }
    }.replace(Regex("[\\s\\-()]+"), "")

    if (latinDigits.startsWith("+")) {
        val cleaned = "+" + latinDigits.drop(1).filter { it.isDigit() }
        return cleaned
    }
    if (latinDigits.startsWith("00")) {
        val cleaned = "+" + latinDigits.drop(2).filter { it.isDigit() }
        return cleaned
    }
    val codeDigits = countryCode.filter { it.isDigit() }
    val localDigits = latinDigits.filter { it.isDigit() }.trimStart('0')
    return if (codeDigits.isNotEmpty() && localDigits.isNotEmpty()) {
        "+$codeDigits$localDigits"
    } else {
        ""
    }
}

fun isValidE164Phone(phone: String): Boolean =
    Regex("^\\+[1-9][0-9]{7,14}$").matches(phone)

suspend fun requestPhoneOtp(
    context: Context,
    e164PhoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null
): PhoneVerificationResult {
    val auth = safeFirebaseAuth(context)
        ?: return PhoneVerificationResult.Error("خدمة التحقق عبر الهاتف غير متاحة في هذه النسخة، يمكنك استخدام الدخول الفوري.")
    val activity = context.findActivity()
        ?: return PhoneVerificationResult.Error("تعذر بدء التحقق من الهاتف من هذا السياق")
    if (!isValidE164Phone(e164PhoneNumber)) {
        return PhoneVerificationResult.Error("أدخل رقم هاتف صحيحاً مع رمز الدولة (مثال: +9647701234567)")
    }

    return suspendCancellableCoroutine { cont ->
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                if (cont.isActive) {
                    cont.resume(PhoneVerificationResult.AutoVerified(credential))
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w("AuthPhone", "Phone verification failed: ${e.message}", e)
                if (cont.isActive) {
                    cont.resume(PhoneVerificationResult.Error(mapPhoneAuthError(e)))
                }
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                if (cont.isActive) {
                    cont.resume(PhoneVerificationResult.CodeSent(verificationId, token))
                }
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164PhoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }

        try {
            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: Exception) {
            if (cont.isActive) {
                cont.resume(PhoneVerificationResult.Error(mapPhoneAuthError(e)))
            }
        }
    }
}

suspend fun verifyPhoneOtp(verificationId: String, smsCode: String): Result<Unit> {
    val cleanCode = smsCode.trim()
    if (cleanCode.length < 6) {
        return Result.failure(IllegalArgumentException("أدخل رمز التحقق المكوّن من 6 أرقام"))
    }
    return try {
        val auth = try {
            FirebaseApp.getInstance()
            Firebase.auth
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("خدمة التحقق السحابي غير متاحة في هذه النسخة"))
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        auth.signInWithCredential(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapPhoneAuthError(e), e))
    }
}

suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): Result<Unit> {
    return try {
        val auth = try {
            FirebaseApp.getInstance()
            Firebase.auth
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("خدمة التحقق السحابي غير متاحة في هذه النسخة"))
        }
        auth.signInWithCredential(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(mapPhoneAuthError(e), e))
    }
}

private fun mapPhoneAuthError(e: Exception): String {
    if (e is FirebaseTooManyRequestsException) {
        return "تم تجاوز الحد المسموح لطلبات التحقق مؤقتاً. انتظر قليلاً ثم أعد المحاولة."
    }
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val rawMsg = e.message.orEmpty()
    return when {
        authCode == "ERROR_OPERATION_NOT_ALLOWED" || rawMsg.contains("operation-not-allowed", ignoreCase = true) ->
            "تسجيل الدخول عبر رقم الهاتف غير مفعّل في Firebase. فعّل خيار (Phone) من Firebase Console → Authentication → Sign-in method."
        authCode == "ERROR_INVALID_PHONE_NUMBER" ->
            "رقم الهاتف غير صالح. تأكد من اختيار رمز الدولة الصحيح."
        authCode == "ERROR_INVALID_VERIFICATION_CODE" ->
            "رمز التحقق غير صحيح، يرجى التأكد وإعادة المحاولة."
        authCode == "ERROR_SESSION_EXPIRED" ->
            "انتهت صلاحية رمز التحقق. اطلب إرسال رمز جديد."
        authCode == "ERROR_CAPTCHA_CHECK_FAILED" || rawMsg.contains("MISSING_CLIENT_IDENTIFIER", ignoreCase = true) ->
            "تعذر إتمام التحقق الأمني من الجهاز. تأكد من اتصال الإنترنت وتحديث خدمات Google Play."
        else -> e.localizedMessage ?: "تعذر التحقق من رقم الهاتف"
    }
}

enum class SocialAuthProvider(
    val providerId: String,
    val displayNameAr: String,
    val testTag: String,
    val scopes: List<String> = emptyList(),
    val customParameters: Map<String, String> = emptyMap()
) {
    FACEBOOK(
        providerId = "facebook.com",
        displayNameAr = "فيسبوك",
        testTag = "social_auth_facebook",
        scopes = listOf("email", "public_profile")
    ),
    GITHUB(
        providerId = "github.com",
        displayNameAr = "GitHub",
        testTag = "social_auth_github",
        scopes = listOf("read:user", "user:email")
    ),
    INSTAGRAM(
        providerId = "oidc.instagram",
        displayNameAr = "إنستغرام",
        testTag = "social_auth_instagram",
        scopes = listOf("openid", "profile", "email")
    ),
    TWITTER(
        providerId = "twitter.com",
        displayNameAr = "X (تويتر)",
        testTag = "social_auth_x"
    ),
    APPLE(
        providerId = "apple.com",
        displayNameAr = "Apple",
        testTag = "social_auth_apple",
        scopes = listOf("email", "name")
    ),
    MICROSOFT(
        providerId = "microsoft.com",
        displayNameAr = "مايكروسوفت",
        testTag = "social_auth_microsoft",
        scopes = listOf("User.Read"),
        customParameters = mapOf("prompt" to "select_account")
    )
}

suspend fun checkPendingOAuthSignIn(): Result<Boolean> {
    return try {
        val auth = try {
            FirebaseApp.getInstance()
            Firebase.auth
        } catch (_: Exception) {
            return Result.success(false)
        }
        val pendingTask = auth.pendingAuthResult ?: return Result.success(false)
        pendingTask.await()
        Result.success(auth.currentUser != null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("AuthOAuth", "Pending OAuth sign-in failed: ${e.message}", e)
        Result.failure(e)
    }
}

fun signInWithSocialProvider(
    context: Context,
    provider: SocialAuthProvider,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    pendingAutoSignInJob: Job? = null
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError("خدمة المصادقة عبر ${provider.displayNameAr} غير مفعّلة في هذه النسخة، يمكنك استخدام الدخول الفوري.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح نافذة تسجيل الدخول عبر ${provider.displayNameAr} من هذا السياق")
        return
    }
    scope.launch {
        try {
            pendingAutoSignInJob?.cancelAndJoin()
            val pending = auth.pendingAuthResult
            if (pending != null) {
                pending.await()
                onAuthSuccess()
                return@launch
            }
            val builder = OAuthProvider.newBuilder(provider.providerId, auth)
            if (provider.scopes.isNotEmpty()) {
                builder.setScopes(provider.scopes)
            }
            provider.customParameters.forEach { (key, value) ->
                builder.addCustomParameter(key, value)
            }
            auth.startActivityForSignInWithProvider(activity, builder.build()).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("AuthOAuth", "Social OAuth failed for ${provider.providerId}: ${e.message}", e)
            onAuthError(mapSocialOAuthError(provider, e))
        }
    }
}

fun mapSocialOAuthError(provider: SocialAuthProvider, e: Exception): String {
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val rawMsg = e.message.orEmpty()
    return when {
        authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            authCode == "ERROR_INVALID_PROVIDER_ID" ||
            rawMsg.contains("operation-not-allowed", ignoreCase = true) ||
            rawMsg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
            rawMsg.contains("identity provider configuration is not found", ignoreCase = true) ||
            rawMsg.contains("invalid-provider-id", ignoreCase = true) ->
            "تسجيل الدخول عبر ${provider.displayNameAr} غير مفعّل في مشروع Firebase حالياً. فعّل المزوّد (${provider.providerId}) من Firebase Console → Authentication → Sign-in method وأضف بيانات التطبيق."
        authCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ||
            rawMsg.contains("account-exists-with-different-credential", ignoreCase = true) ->
            "هذا البريد الإلكتروني مسجّل مسبقاً بطريقة دخول أخرى. سجّل الدخول بالطريقة السابقة أولاً."
        authCode == "ERROR_WEB_CONTEXT_CANCELED" ||
            authCode == "ERROR_USER_CANCELLED" ||
            rawMsg.contains("canceled", ignoreCase = true) ||
            rawMsg.contains("cancelled", ignoreCase = true) ->
            "تم إلغاء عملية تسجيل الدخول عبر ${provider.displayNameAr}."
        authCode == "ERROR_WEB_CONTEXT_ALREADY_PRESENTED" ->
            "نافذة المصادقة مفتوحة بالفعل، يرجى إتمامها أولاً."
        authCode == "ERROR_NETWORK_REQUEST_FAILED" ||
            rawMsg.contains("network", ignoreCase = true) ->
            "تعذر الاتصال بالإنترنت لإتمام تسجيل الدخول عبر ${provider.displayNameAr}."
        else -> e.localizedMessage ?: "تعذر إتمام تسجيل الدخول عبر ${provider.displayNameAr}"
    }
}

