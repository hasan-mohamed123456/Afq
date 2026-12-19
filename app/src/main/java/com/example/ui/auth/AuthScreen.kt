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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.SocialAuthProvider
import com.example.auth.checkPendingOAuthSignIn
import com.example.auth.getAppSigningSha1
import com.example.auth.onGoogleSignInClicked
import com.example.auth.onGoogleWebOAuthClicked
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.compressAvatarToBase64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

enum class AuthMode {
    SIGN_IN,
    SIGN_UP
}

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
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember(initialMode) { mutableStateOf(initialMode) }
    var isSigningIn by remember { mutableStateOf(false) }
    var isGoogleBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showGoogleBrowserHint by remember { mutableStateOf(false) }

    // Sign In fields
    var signInIdentifier by remember { mutableStateOf("") }
    var signInPassword by remember { mutableStateOf("") }
    var signInPasswordVisible by remember { mutableStateOf(false) }

    // Create Account fields (no phone number required)
    var fullName by remember { mutableStateOf("") }
    var handleInput by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var signUpConfirmPassword by remember { mutableStateOf("") }
    var signUpPasswordVisible by remember { mutableStateOf(false) }
    var avatarBase64 by remember { mutableStateOf<String?>(null) }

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
        val pending = checkPendingOAuthSignIn()
        if (pending.getOrNull() == true) {
            onAuthSuccess()
        } else if (pending.isFailure) {
            errorMessage = pending.exceptionOrNull()?.localizedMessage
                ?: "تعذر إكمال تسجيل الدخول عبر Google، أعد المحاولة."
            showGoogleBrowserHint = true
        }
    }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            scrollState.animateScrollTo(0)
        }
    }

    val triggerGoogleWebOAuth = {
        errorMessage = null
        showGoogleBrowserHint = false
        isGoogleBusy = true
        onGoogleWebOAuthClicked(
            context = context,
            onAuthSuccess = {
                isGoogleBusy = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isGoogleBusy = false
                errorMessage = msg
                showGoogleBrowserHint = true
            },
            scope = scope,
            onAuthCancelled = {
                isGoogleBusy = false
                errorMessage = "تم إلغاء نافذة تسجيل الدخول عبر Google."
            }
        )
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
                .verticalScroll(scrollState)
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
                    text = "دخول Google السحابي أو الدخول العادي أونلاين عبر WebSocket مجاني",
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
                    // One-Tap Instant Entry Hero Button
                    Button(
                        onClick = {
                            errorMessage = null
                            isSigningIn = true
                            scope.launch {
                                try {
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
                                        val res = try {
                                            onRegisterAccount(quickProfile, "ofuq_quick_${localUid.takeLast(6)}")
                                        } catch (ce: CancellationException) {
                                            throw ce
                                        } catch (_: Exception) {
                                            Result.success(quickProfile)
                                        }
                                        isSigningIn = false
                                        onInstantRegister(res.getOrElse { quickProfile })
                                    }
                                } catch (ce: CancellationException) {
                                    isSigningIn = false
                                    throw ce
                                } catch (_: Exception) {
                                    isSigningIn = false
                                    errorMessage = "تعذر الدخول الفوري مؤقتاً، أعد المحاولة."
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
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.Bolt, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = savedAccounts.firstOrNull()?.let {
                                "دخول فوري أونلاين (${it.displayName})"
                            } ?: "دخول فوري أونلاين (WebSocket مجاني)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Google Cloud Sign-In + Reliable Browser Fallback (grouped tightly)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                showGoogleBrowserHint = false
                                isGoogleBusy = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isGoogleBusy = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGoogleBusy = false
                                        errorMessage = msg
                                        showGoogleBrowserHint = true
                                    },
                                    scope = scope,
                                    onAuthCancelled = { note ->
                                        isGoogleBusy = false
                                        if (!note.isNullOrBlank()) {
                                            errorMessage = note
                                            showGoogleBrowserHint = true
                                        }
                                    }
                                )
                            },
                            enabled = !isSigningIn && !isGoogleBusy,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isGoogleBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Cloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "الدخول عبر Google (مزامنة أونلاين)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Reliable direct browser OAuth fallback (bypasses SHA-1 Credential Manager issues)
                        TextButton(
                            onClick = triggerGoogleWebOAuth,
                            enabled = !isSigningIn && !isGoogleBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("google_web_oauth_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "دخول Google عبر المتصفح (بديل موثوق)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Always-visible error banner directly below primary actions
                    AnimatedVisibility(visible = errorMessage != null) {
                        val currentErr = errorMessage.orEmpty()
                        val sha1Value = remember(context, currentErr, showGoogleBrowserHint) {
                            if (showGoogleBrowserHint || currentErr.contains("SHA-1", ignoreCase = true)) {
                                getAppSigningSha1(context)
                            } else {
                                null
                            }
                        }
                        ErrorBanner(
                            message = currentErr,
                            showBrowserFallback = showGoogleBrowserHint,
                            onTryBrowserFallback = triggerGoogleWebOAuth,
                            sha1ToCopy = sha1Value,
                            onCopySha1 = { sha ->
                                clipboard.setText(AnnotatedString(sha))
                                errorMessage = "تم نسخ بصمة التوقيع SHA-1 ($sha). أضفها في Firebase عند بناء APK جديد أو اضغط «فتح عبر المتصفح»."
                            }
                        )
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
                                                        signInIdentifier = acc.handle.ifBlank { acc.displayName }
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
                                                                text = "@${acc.handle}",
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
                                    label = { Text("اسم المستخدم أو الاسم") },
                                    placeholder = { Text("@hasan أو حسن محمد") },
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

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        if (signInIdentifier.isBlank() || signInPassword.isBlank()) {
                                            errorMessage = "أدخل اسم المستخدم أو الاسم مع كلمة المرور"
                                            return@Button
                                        }
                                        isSigningIn = true
                                        scope.launch {
                                            try {
                                                onSignInWithCredentials(signInIdentifier, signInPassword)
                                                    .onSuccess { restoredProfile ->
                                                        isSigningIn = false
                                                        onInstantRegister(restoredProfile)
                                                    }
                                                    .onFailure { err ->
                                                        isSigningIn = false
                                                        errorMessage = err.localizedMessage ?: "بيانات الدخول غير صحيحة"
                                                    }
                                            } catch (ce: CancellationException) {
                                                isSigningIn = false
                                                throw ce
                                            } catch (_: Exception) {
                                                isSigningIn = false
                                                errorMessage = "تعذر تسجيل الدخول، أعد المحاولة"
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
                                // SIGN UP MODE (No phone number required)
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
                                        name = fullName.ifBlank { "أفق" },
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

                                Button(
                                    onClick = {
                                        val cleanName = fullName.trim()
                                        errorMessage = null
                                        if (cleanName.isEmpty()) {
                                            errorMessage = "أدخل اسمك الكامل للمتابعة"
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
                                        val localUid = "local_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                                        val resolvedHandle = handleInput.trim().ifEmpty {
                                            val handleBase = cleanName.lowercase()
                                                .replace(Regex("[^a-z0-9_]"), "_")
                                                .trim('_')
                                                .ifEmpty { "ofuq" }
                                            "${handleBase.take(16)}_${localUid.takeLast(4)}"
                                        }
                                        val profile = UserProfile(
                                            id = localUid,
                                            uid = localUid,
                                            displayName = cleanName.take(80),
                                            handle = resolvedHandle,
                                            about = "مرحباً! أستخدم أفق",
                                            photoBase64 = avatarBase64,
                                            online = true
                                        )
                                        isSigningIn = true
                                        scope.launch {
                                            try {
                                                onRegisterAccount(profile, signUpPassword)
                                                    .onSuccess { registered ->
                                                        isSigningIn = false
                                                        onInstantRegister(registered)
                                                    }
                                                    .onFailure { err ->
                                                        isSigningIn = false
                                                        errorMessage = err.localizedMessage ?: "تعذر إنشاء الحساب"
                                                    }
                                            } catch (ce: CancellationException) {
                                                isSigningIn = false
                                                throw ce
                                            } catch (_: Exception) {
                                                isSigningIn = false
                                                errorMessage = "تعذر إنشاء الحساب، أعد المحاولة"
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
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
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
private fun ErrorBanner(
    message: String,
    showBrowserFallback: Boolean = false,
    onTryBrowserFallback: (() -> Unit)? = null,
    sha1ToCopy: String? = null,
    onCopySha1: ((String) -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_error_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }
            if ((showBrowserFallback && onTryBrowserFallback != null) || (!sha1ToCopy.isNullOrBlank() && onCopySha1 != null)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (showBrowserFallback && onTryBrowserFallback != null) {
                        TextButton(
                            onClick = onTryBrowserFallback,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("auth_error_browser_fallback_button")
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("فتح عبر المتصفح", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (!sha1ToCopy.isNullOrBlank() && onCopySha1 != null) {
                        TextButton(
                            onClick = { onCopySha1(sha1ToCopy) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("auth_error_copy_sha1_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("نسخ SHA-1", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
