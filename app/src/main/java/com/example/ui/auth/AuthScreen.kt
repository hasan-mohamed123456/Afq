package com.example.ui.auth

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.PhoneVerificationResult
import com.example.auth.SocialAuthProvider
import com.example.auth.attemptAutoSignIn
import com.example.auth.checkPendingOAuthSignIn
import com.example.auth.isValidE164Phone
import com.example.auth.normalizePhoneToE164
import com.example.auth.onGoogleSignInClicked
import com.example.auth.requestPhoneOtp
import com.example.auth.signInWithPhoneCredential
import com.example.auth.signInWithSocialProvider
import com.example.auth.verifyPhoneOtp
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.compressAvatarToBase64
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

enum class AuthMode {
    SIGN_IN,
    SIGN_UP
}

private val CommonCountryCodes = listOf(
    "+964" to "العراق (+964)",
    "+966" to "السعودية (+966)",
    "+971" to "الإمارات (+971)",
    "+20" to "مصر (+20)",
    "+962" to "الأردن (+962)",
    "+965" to "الكويت (+965)",
    "+974" to "قطر (+974)",
    "+212" to "المغرب (+212)",
    "+1" to "الولايات المتحدة (+1)"
)

@Composable
fun AuthScreen(
    initialMode: AuthMode = AuthMode.SIGN_IN,
    savedAccounts: List<UserProfile> = emptyList(),
    onAuthSuccess: () -> Unit,
    onSignInWithCredentials: suspend (identifier: String, password: String) -> Result<UserProfile> = { _, _ ->
        Result.failure(IllegalStateException("لا توجد بيانات مطابقة"))
    },
    onRegisterAccount: suspend (profile: UserProfile, password: String) -> Result<UserProfile> = { profile, _ ->
        Result.success(profile)
    },
    onInstantRegister: (UserProfile) -> Unit = {},
    onSavePendingRegistration: suspend (name: String, phone: String?, photoBase64: String?) -> Unit = { _, _, _ -> },
    onSocialSignInOverride: ((SocialAuthProvider) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember(initialMode) { mutableStateOf(initialMode) }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // Sign In fields
    var signInIdentifier by remember { mutableStateOf("") }
    var signInPassword by remember { mutableStateOf("") }
    var signInPasswordVisible by remember { mutableStateOf(false) }

    // Create Account fields
    var fullName by remember { mutableStateOf("") }
    var selectedCountryCode by remember { mutableStateOf("+964") }
    var showCountryDropdown by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }
    var handleInput by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var signUpConfirmPassword by remember { mutableStateOf("") }
    var signUpPasswordVisible by remember { mutableStateOf(false) }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }

    // OTP state
    var sentPhoneE164 by remember { mutableStateOf<String?>(null) }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var otpCode by remember { mutableStateOf("") }
    var resendSecondsRemaining by remember { mutableIntStateOf(0) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = compressAvatarToBase64(context, uri)
                if (encoded != null) {
                    avatarBase64 = encoded
                } else {
                    errorMessage = "تعذر معالجة الصورة المختارة، جرّب صورة أخرى"
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val pendingCompleted = try {
            checkPendingOAuthSignIn().getOrDefault(false)
        } catch (_: Exception) {
            false
        }
        if (pendingCompleted) {
            onAuthSuccess()
        } else {
            autoSignInJob = attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    LaunchedEffect(resendSecondsRemaining) {
        if (resendSecondsRemaining > 0) {
            delay(1000L)
            resendSecondsRemaining--
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "authHeroPulse")
            val badgePulse by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.07f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1600, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "authBadgePulse"
            )

            // Sleek Telegram-style Brand Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = badgePulse
                                scaleY = badgePulse
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubble,
                            contentDescription = stringResource(R.string.app_name),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (authMode == AuthMode.SIGN_IN) "مرحباً بعودتك" else stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "دخول فوري بضغطة واحدة، أو عبر Google، أو بحسابك الشخصي",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main Auth Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (verificationId == null) {
                        // One-Tap Instant Entry + Google Sign-In Hero Strip
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val activeAutoJob = autoSignInJob
                                        autoSignInJob = null
                                        errorMessage = null
                                        infoMessage = null
                                        isSigningIn = true
                                        scope.launch {
                                            activeAutoJob?.cancel()
                                            val existing = savedAccounts.firstOrNull()
                                            if (existing != null) {
                                                isSigningIn = false
                                                onInstantRegister(existing)
                                            } else {
                                                val localUid = "local_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                                                val quickName = fullName.trim().ifBlank { "عضو أفق" }.take(80)
                                                val quickHandle = "ofuq_${localUid.takeLast(5)}"
                                                val quickProfile = UserProfile(
                                                    id = localUid,
                                                    uid = localUid,
                                                    displayName = quickName,
                                                    handle = quickHandle,
                                                    about = "مرحباً! أستخدم أفق",
                                                    photoBase64 = avatarBase64,
                                                    online = true
                                                )
                                                val res = onRegisterAccount(quickProfile, "ofuq_quick_${localUid.takeLast(6)}")
                                                isSigningIn = false
                                                val resolved = res.getOrElse { quickProfile }
                                                onInstantRegister(resolved)
                                            }
                                        }
                                    },
                                    enabled = !isSigningIn,
                                    shape = RoundedCornerShape(22.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("quick_one_tap_enter_button")
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = savedAccounts.firstOrNull()?.let {
                                                "دخول فوري بضغطة واحدة (${it.displayName})"
                                            } ?: "دخول فوري بضغطة واحدة",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        val activeAutoJob = autoSignInJob
                                        autoSignInJob = null
                                        errorMessage = null
                                        infoMessage = null
                                        isSigningIn = true
                                        val pendingPhone = normalizePhoneToE164(selectedCountryCode, phoneInput)
                                            .takeIf { isValidE164Phone(it) }
                                        scope.launch {
                                            if (authMode == AuthMode.SIGN_UP &&
                                                (fullName.isNotBlank() || pendingPhone != null || avatarBase64 != null)
                                            ) {
                                                onSavePendingRegistration(
                                                    fullName.trim().ifBlank { pendingPhone ?: "مستخدم أفق" },
                                                    pendingPhone,
                                                    avatarBase64
                                                )
                                            }
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = {
                                                    isSigningIn = false
                                                    onAuthSuccess()
                                                },
                                                onAuthError = { msg ->
                                                    isSigningIn = false
                                                    errorMessage = msg
                                                },
                                                scope = scope,
                                                onAuthCancelled = { diag ->
                                                    isSigningIn = false
                                                    errorMessage = buildString {
                                                        append("تم إلغاء الدخول عبر Google. يمكنك استخدام الدخول الفوري أو حسابك.")
                                                        if (!diag.isNullOrBlank()) {
                                                            append("\n\n")
                                                            append(diag)
                                                        }
                                                    }
                                                },
                                                pendingAutoSignInJob = activeAutoJob
                                            )
                                        }
                                    },
                                    enabled = !isSigningIn,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_social_google),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.sign_in_with_google),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Segmented Mode Toggle: Sign In vs Create Account
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AuthModeTabButton(
                                    label = "تسجيل الدخول",
                                    selected = authMode == AuthMode.SIGN_IN,
                                    onClick = {
                                        authMode = AuthMode.SIGN_IN
                                        errorMessage = null
                                        infoMessage = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_tab_signin")
                                )
                                AuthModeTabButton(
                                    label = "إنشاء حساب",
                                    selected = authMode == AuthMode.SIGN_UP,
                                    onClick = {
                                        authMode = AuthMode.SIGN_UP
                                        errorMessage = null
                                        infoMessage = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_tab_signup")
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = authMode,
                            transitionSpec = {
                                val forward = targetState == AuthMode.SIGN_UP
                                (slideInHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    initialOffsetX = { if (forward) (it * 0.25f).toInt() else -(it * 0.25f).toInt() }
                                ) + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally(
                                        animationSpec = tween(180),
                                        targetOffsetX = { if (forward) -(it * 0.18f).toInt() else (it * 0.18f).toInt() }
                                    ) + fadeOut(tween(150)))
                            },
                            label = "authModeAnim"
                        ) { activeAuthMode ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                        if (activeAuthMode == AuthMode.SIGN_IN) {
                            // Saved accounts quick-select strip
                            if (savedAccounts.isNotEmpty()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "حساباتك المسجّلة على هذا الجهاز:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        savedAccounts.forEach { acc ->
                                            Surface(
                                                onClick = {
                                                    signInIdentifier = acc.phoneNumber ?: acc.handle
                                                    errorMessage = null
                                                },
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                modifier = Modifier.testTag("saved_account_${acc.uid}")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                ) {
                                                    UserAvatar(
                                                        name = acc.displayName,
                                                        photoUrl = acc.photoUrl,
                                                        photoBase64 = acc.photoBase64,
                                                        size = 32.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Column {
                                                        Text(
                                                            text = acc.displayName,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = acc.phoneNumber ?: "@${acc.handle}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = signInIdentifier,
                                onValueChange = {
                                    signInIdentifier = it
                                    errorMessage = null
                                },
                                label = { Text("رقم الهاتف أو اسم المستخدم") },
                                placeholder = { Text("+9647701234567 أو @hasan") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signin_identifier_input")
                            )

                            OutlinedTextField(
                                value = signInPassword,
                                onValueChange = {
                                    signInPassword = it
                                    errorMessage = null
                                },
                                label = { Text("كلمة المرور") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { signInPasswordVisible = !signInPasswordVisible }) {
                                        Icon(
                                            imageVector = if (signInPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (signInPasswordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                        )
                                    }
                                },
                                visualTransformation = if (signInPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signin_password_input")
                            )

                            AnimatedVisibility(visible = errorMessage != null) {
                                ErrorBanner(errorMessage.orEmpty())
                            }

                            Button(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    if (signInIdentifier.isBlank() || signInPassword.isBlank()) {
                                        errorMessage = "أدخل رقم الهاتف أو اسم المستخدم مع كلمة المرور"
                                        return@Button
                                    }
                                    isSigningIn = true
                                    scope.launch {
                                        onSignInWithCredentials(signInIdentifier, signInPassword)
                                            .onSuccess { restoredProfile ->
                                                isSigningIn = false
                                                autoSignInJob?.cancel()
                                                onInstantRegister(restoredProfile)
                                            }
                                            .onFailure { err ->
                                                isSigningIn = false
                                                errorMessage = err.localizedMessage ?: "بيانات الدخول غير صحيحة"
                                            }
                                    }
                                },
                                enabled = !isSigningIn,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("signin_submit_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "تسجيل الدخول",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            val looksLikePhone = signInIdentifier.count { it.isDigit() } >= 7
                            val signInPhoneE164 = remember(signInIdentifier) {
                                normalizePhoneToE164("+964", signInIdentifier)
                            }
                            if (looksLikePhone && isValidE164Phone(signInPhoneE164)) {
                                OutlinedButton(
                                    onClick = {
                                        val activeAutoJob = autoSignInJob
                                        autoSignInJob = null
                                        errorMessage = null
                                        isSigningIn = true
                                        scope.launch {
                                            activeAutoJob?.cancel()
                                            when (val res = requestPhoneOtp(context, signInPhoneE164)) {
                                                is PhoneVerificationResult.CodeSent -> {
                                                    sentPhoneE164 = signInPhoneE164
                                                    verificationId = res.verificationId
                                                    resendToken = res.resendToken
                                                    resendSecondsRemaining = 60
                                                    infoMessage = "تم إرسال رمز التحقق إلى $signInPhoneE164"
                                                    isSigningIn = false
                                                }
                                                is PhoneVerificationResult.AutoVerified -> {
                                                    signInWithPhoneCredential(res.credential)
                                                        .onSuccess {
                                                            isSigningIn = false
                                                            onAuthSuccess()
                                                        }
                                                        .onFailure { err ->
                                                            isSigningIn = false
                                                            errorMessage = err.localizedMessage ?: "تعذر التحقق التلقائي"
                                                        }
                                                }
                                                is PhoneVerificationResult.Error -> {
                                                    isSigningIn = false
                                                    errorMessage = res.message
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isSigningIn,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("signin_otp_button")
                                ) {
                                    Icon(Icons.Filled.Sms, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("الدخول برمز التحقق SMS (OTP)")
                                }
                            }

                            TextButton(
                                onClick = {
                                    authMode = AuthMode.SIGN_UP
                                    errorMessage = null
                                },
                                modifier = Modifier.testTag("switch_to_signup_link")
                            ) {
                                Text("ليس لديك حساب؟ أنشئ حساباً جديداً")
                            }
                        } else {
                            // SIGN UP MODE
                            Box(
                                contentAlignment = Alignment.BottomEnd,
                                modifier = Modifier
                                    .clickable(enabled = !isSigningIn) {
                                        avatarPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("auth_avatar_picker")
                            ) {
                                UserAvatar(
                                    name = fullName.ifBlank { "واتس" },
                                    photoBase64 = avatarBase64,
                                    size = 80.dp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary)
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = "اختر صورة الحساب",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (avatarBase64 == null) "إضافة صورة شخصية (اختياري)" else "اضغط لتغيير الصورة",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { if (it.length <= 80) fullName = it },
                                label = { Text("الاسم الكامل") },
                                placeholder = { Text("مثال: حسن محمد") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .height(56.dp)
                                            .clickable(enabled = !isSigningIn) { showCountryDropdown = true }
                                            .testTag("country_code_selector")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                text = selectedCountryCode,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Icon(
                                                imageVector = Icons.Filled.ArrowDropDown,
                                                contentDescription = "اختر رمز الدولة"
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showCountryDropdown,
                                        onDismissRequest = { showCountryDropdown = false }
                                    ) {
                                        CommonCountryCodes.forEach { (code, label) ->
                                            DropdownMenuItem(
                                                text = { Text(label) },
                                                onClick = {
                                                    selectedCountryCode = code
                                                    showCountryDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { phoneInput = it },
                                    label = { Text("رقم الهاتف") },
                                    placeholder = { Text("7701234567") },
                                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(14.dp),
                                    enabled = !isSigningIn,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("phone_number_input")
                                )
                            }

                            OutlinedTextField(
                                value = handleInput,
                                onValueChange = { raw ->
                                    handleInput = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(28)
                                },
                                label = { Text("اسم المستخدم @handle (اختياري)") },
                                placeholder = { Text("hasan_2026") },
                                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_handle_input")
                            )

                            OutlinedTextField(
                                value = signUpPassword,
                                onValueChange = {
                                    signUpPassword = it
                                    errorMessage = null
                                },
                                label = { Text("كلمة المرور (6 أحرف على الأقل)") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { signUpPasswordVisible = !signUpPasswordVisible }) {
                                        Icon(
                                            imageVector = if (signUpPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (signUpPasswordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                        )
                                    }
                                },
                                visualTransformation = if (signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_password_input")
                            )

                            OutlinedTextField(
                                value = signUpConfirmPassword,
                                onValueChange = {
                                    signUpConfirmPassword = it
                                    errorMessage = null
                                },
                                label = { Text("تأكيد كلمة المرور") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                visualTransformation = if (signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("signup_confirm_password_input")
                            )

                            AnimatedVisibility(visible = errorMessage != null) {
                                ErrorBanner(errorMessage.orEmpty())
                            }

                            val e164Preview = remember(selectedCountryCode, phoneInput) {
                                normalizePhoneToE164(selectedCountryCode, phoneInput)
                            }

                            Button(
                                onClick = {
                                    val cleanName = fullName.trim()
                                    errorMessage = null
                                    infoMessage = null
                                    if (cleanName.isEmpty()) {
                                        errorMessage = "أدخل اسمك الكامل للمتابعة"
                                        return@Button
                                    }
                                    if (!isValidE164Phone(e164Preview)) {
                                        errorMessage = "أدخل رقم هاتف صحيحاً (مثال: 7701234567)"
                                        return@Button
                                    }
                                    if (signUpPassword.trim().length < 6) {
                                        errorMessage = "كلمة المرور يجب أن تكون 6 أحرف على الأقل لحماية حسابك"
                                        return@Button
                                    }
                                    if (signUpPassword != signUpConfirmPassword) {
                                        errorMessage = "كلمتا المرور غير متطابقتين"
                                        return@Button
                                    }
                                    val digitsTail = e164Preview.filter { it.isDigit() }.takeLast(4).ifEmpty { "01" }
                                    val resolvedHandle = handleInput.trim().ifEmpty {
                                        val handleBase = cleanName.lowercase()
                                            .replace(Regex("[^a-z0-9_]"), "_")
                                            .trim('_')
                                            .ifEmpty { "user" }
                                        "${handleBase.take(16)}_$digitsTail"
                                    }
                                    val localUid = "local_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                                    val profile = UserProfile(
                                        id = localUid,
                                        uid = localUid,
                                        displayName = cleanName.take(80),
                                        phoneNumber = e164Preview,
                                        handle = resolvedHandle,
                                        about = "مرحباً! أستخدم أفق",
                                        photoBase64 = avatarBase64,
                                        online = true
                                    )
                                    isSigningIn = true
                                    scope.launch {
                                        onRegisterAccount(profile, signUpPassword)
                                            .onSuccess { registered ->
                                                isSigningIn = false
                                                autoSignInJob?.cancel()
                                                onInstantRegister(registered)
                                            }
                                            .onFailure { err ->
                                                isSigningIn = false
                                                errorMessage = err.localizedMessage ?: "تعذر إنشاء الحساب"
                                            }
                                    }
                                },
                                enabled = !isSigningIn,
                                shape = RoundedCornerShape(26.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("instant_register_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "إنشاء الحساب والدخول فوراً",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                            }

                            OutlinedButton(
                                onClick = {
                                    val activeAutoJob = autoSignInJob
                                    autoSignInJob = null
                                    errorMessage = null
                                    infoMessage = null
                                    if (!isValidE164Phone(e164Preview)) {
                                        errorMessage = "أدخل رقم هاتف صحيحاً مع رمز الدولة لإرسال رمز التحقق"
                                        return@OutlinedButton
                                    }
                                    isSigningIn = true
                                    scope.launch {
                                        activeAutoJob?.cancel()
                                        if (fullName.isNotBlank() || avatarBase64 != null) {
                                            onSavePendingRegistration(
                                                fullName.trim().ifBlank { e164Preview },
                                                e164Preview,
                                                avatarBase64
                                            )
                                        }
                                        when (val res = requestPhoneOtp(context, e164Preview)) {
                                            is PhoneVerificationResult.CodeSent -> {
                                                sentPhoneE164 = e164Preview
                                                verificationId = res.verificationId
                                                resendToken = res.resendToken
                                                resendSecondsRemaining = 60
                                                infoMessage = "تم إرسال رمز التحقق إلى $e164Preview"
                                                isSigningIn = false
                                            }
                                            is PhoneVerificationResult.AutoVerified -> {
                                                signInWithPhoneCredential(res.credential)
                                                    .onSuccess {
                                                        isSigningIn = false
                                                        onAuthSuccess()
                                                    }
                                                    .onFailure { err ->
                                                        isSigningIn = false
                                                        errorMessage = err.localizedMessage ?: "تعذر إتمام التحقق التلقائي"
                                                    }
                                            }
                                            is PhoneVerificationResult.Error -> {
                                                isSigningIn = false
                                                errorMessage = res.message
                                            }
                                        }
                                    }
                                },
                                enabled = !isSigningIn && phoneInput.isNotBlank(),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("send_otp_button")
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("التحقق برمز OTP (مزامنة سحابية)")
                            }

                            TextButton(
                                onClick = {
                                    authMode = AuthMode.SIGN_IN
                                    errorMessage = null
                                },
                                modifier = Modifier.testTag("switch_to_signin_link")
                            ) {
                                Text("لديك حساب بالفعل؟ سجّل الدخول")
                            }
                        }
                            }
                        }
                    } else {
                        // Step 2: Enter 6-digit OTP code
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "الرقم: ${sentPhoneE164 ?: phoneInput}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = {
                                    verificationId = null
                                    otpCode = ""
                                    errorMessage = null
                                    infoMessage = null
                                },
                                enabled = !isSigningIn,
                                modifier = Modifier.testTag("change_phone_button")
                            ) {
                                Text("رجوع")
                            }
                        }

                        if (infoMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (errorMessage != null) {
                            ErrorBanner(errorMessage.orEmpty())
                        }

                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { input -> otpCode = input.filter { it.isDigit() }.take(6) },
                            label = { Text("رمز التحقق (6 أرقام)") },
                            placeholder = { Text("123456") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            enabled = !isSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_code_input")
                        )

                        Button(
                            onClick = {
                                val activeVerId = verificationId ?: return@Button
                                errorMessage = null
                                isSigningIn = true
                                scope.launch {
                                    verifyPhoneOtp(activeVerId, otpCode)
                                        .onSuccess {
                                            isSigningIn = false
                                            onAuthSuccess()
                                        }
                                        .onFailure { err ->
                                            isSigningIn = false
                                            errorMessage = err.localizedMessage ?: "رمز التحقق غير صحيح"
                                        }
                                }
                            },
                            enabled = !isSigningIn && otpCode.length == 6,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("verify_otp_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جارٍ التحقق...")
                            } else {
                                Text("تأكيد الرمز والدخول للتطبيق")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val targetPhone = sentPhoneE164 ?: return@OutlinedButton
                                errorMessage = null
                                isSigningIn = true
                                scope.launch {
                                    when (val res = requestPhoneOtp(context, targetPhone, resendToken)) {
                                        is PhoneVerificationResult.CodeSent -> {
                                            verificationId = res.verificationId
                                            resendToken = res.resendToken
                                            resendSecondsRemaining = 60
                                            infoMessage = "تمت إعادة إرسال الرمز إلى $targetPhone"
                                            isSigningIn = false
                                        }
                                        is PhoneVerificationResult.AutoVerified -> {
                                            signInWithPhoneCredential(res.credential)
                                                .onSuccess {
                                                    isSigningIn = false
                                                    onAuthSuccess()
                                                }
                                                .onFailure { err ->
                                                    isSigningIn = false
                                                    errorMessage = err.localizedMessage
                                                }
                                        }
                                        is PhoneVerificationResult.Error -> {
                                            isSigningIn = false
                                            errorMessage = res.message
                                        }
                                    }
                                }
                            },
                            enabled = !isSigningIn && resendSecondsRemaining == 0,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("resend_otp_button")
                        ) {
                            Text(
                                if (resendSecondsRemaining > 0) {
                                    "إعادة إرسال الرمز خلال $resendSecondsRemaining ث"
                                } else {
                                    "إعادة إرسال رمز التحقق"
                                }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "  أو عبر منصات أخرى  ",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    val launchSocialProvider: (SocialAuthProvider) -> Unit = { provider ->
                        errorMessage = null
                        infoMessage = null
                        if (onSocialSignInOverride != null) {
                            onSocialSignInOverride(provider)
                        } else {
                            val activeAutoJob = autoSignInJob
                            autoSignInJob = null
                            isSigningIn = true
                            val pendingPhone = normalizePhoneToE164(selectedCountryCode, phoneInput)
                                .takeIf { isValidE164Phone(it) }
                            scope.launch {
                                if (authMode == AuthMode.SIGN_UP &&
                                    (fullName.isNotBlank() || pendingPhone != null || avatarBase64 != null)
                                ) {
                                    onSavePendingRegistration(
                                        fullName.trim().ifBlank { pendingPhone ?: provider.displayNameAr },
                                        pendingPhone,
                                        avatarBase64
                                    )
                                }
                                signInWithSocialProvider(
                                    context = context,
                                    provider = provider,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    pendingAutoSignInJob = activeAutoJob
                                )
                            }
                        }
                    }

                    // Additional OAuth social login / sign-up providers
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SocialProviderButton(
                                provider = SocialAuthProvider.FACEBOOK,
                                iconRes = R.drawable.ic_social_facebook,
                                tintIcon = false,
                                accentColor = Color(0xFF1877F2),
                                enabled = !isSigningIn,
                                onClick = { launchSocialProvider(SocialAuthProvider.FACEBOOK) },
                                modifier = Modifier.weight(1f)
                            )
                            SocialProviderButton(
                                provider = SocialAuthProvider.INSTAGRAM,
                                iconRes = R.drawable.ic_social_instagram,
                                tintIcon = false,
                                accentColor = Color(0xFFE1306C),
                                enabled = !isSigningIn,
                                onClick = { launchSocialProvider(SocialAuthProvider.INSTAGRAM) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SocialProviderButton(
                                provider = SocialAuthProvider.GITHUB,
                                iconRes = R.drawable.ic_social_github,
                                tintIcon = true,
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                enabled = !isSigningIn,
                                onClick = { launchSocialProvider(SocialAuthProvider.GITHUB) },
                                modifier = Modifier.weight(1f)
                            )
                            SocialProviderButton(
                                provider = SocialAuthProvider.TWITTER,
                                iconRes = R.drawable.ic_social_x,
                                tintIcon = true,
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                enabled = !isSigningIn,
                                onClick = { launchSocialProvider(SocialAuthProvider.TWITTER) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SocialProviderButton(
                                provider = SocialAuthProvider.APPLE,
                                iconRes = R.drawable.ic_social_apple,
                                tintIcon = true,
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                enabled = !isSigningIn,
                                onClick = { launchSocialProvider(SocialAuthProvider.APPLE) },
                                modifier = Modifier.weight(1f)
                            )
                            SocialProviderButton(
                                provider = SocialAuthProvider.MICROSOFT,
                                iconRes = R.drawable.ic_social_microsoft,
                                tintIcon = false,
                                accentColor = MaterialTheme.colorScheme.primary,
                                enabled = !isSigningIn,
                                onClick = { launchSocialProvider(SocialAuthProvider.MICROSOFT) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.encrypted_badge),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AuthModeTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SocialProviderButton(
    provider: SocialAuthProvider,
    iconRes: Int,
    tintIcon: Boolean,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.24f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(provider.testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = provider.displayNameAr,
                colorFilter = if (tintIcon) ColorFilter.tint(MaterialTheme.colorScheme.onSurface) else null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = provider.displayNameAr,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
