package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.onGoogleSignInClicked
import com.example.ui.components.CinovaGradientButton
import com.example.ui.components.CinovaLogo
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaAmber
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun CinovaSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF281C02), CinemaBlack),
                    radius = 900f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CinovaLogo(size = 112.dp, cornerRadius = 24.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "CINOVA",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = CinovaGold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Nepal's Premium OTT Cinema",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(28.dp))
            CircularProgressIndicator(
                color = CinovaGold,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun GoogleCloudAuthGateScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1E1502), CinemaBlack, CinemaBlack)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CinovaLogo(size = 104.dp, cornerRadius = 24.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "CINOVA",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = CinovaGold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Premium Movie Streaming for Nepal",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CinemaSurface,
                border = BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = CinovaGold,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Secure Cloud Verification",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Verify your device session with Google to connect securely to Cinova's cloud catalog, subscriptions, and single-device protection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusRedContainer,
                            border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFB4B4),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    if (isLoading) {
                        CircularProgressIndicator(color = CinovaGold, modifier = Modifier.size(32.dp))
                    } else {
                        CinovaGradientButton(
                            text = "Continue with Google",
                            onClick = {
                                errorMsg = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMsg = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isLoading = false }
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "google_sign_in_button"
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.PhoneAndroid,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Strict single-device streaming protection enabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }
    }
}

private enum class AuthPortalMode { USER_LOGIN, REGISTER, ADMIN_LOGIN }

@Composable
fun CinovaAuthPortalScreen(
    isBusy: Boolean,
    bannerMessage: Pair<String, Boolean>?,
    isGoogleOwnerAdmin: Boolean,
    onLogin: (username: String, password: String) -> Unit,
    onRegister: (username: String, password: String, confirm: String, onSuccess: () -> Unit) -> Unit,
    onDismissBanner: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
) {
    var mode by remember { mutableStateOf(AuthPortalMode.USER_LOGIN) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF201502), CinemaBlack, CinemaBlack)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CinovaLogo(size = 86.dp, cornerRadius = 20.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "CINOVA",
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = CinovaGold
                )
                Text(
                    text = when (mode) {
                        AuthPortalMode.USER_LOGIN -> "Sign in to stream Nepal's finest cinema"
                        AuthPortalMode.REGISTER -> "Create your Cinova viewer account"
                        AuthPortalMode.ADMIN_LOGIN -> "Protected Administrator Console"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Mode selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CinemaSurface)
                        .border(1.dp, CinemaBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        AuthPortalMode.USER_LOGIN to "Login",
                        AuthPortalMode.REGISTER to "Register",
                        AuthPortalMode.ADMIN_LOGIN to "Admin",
                    ).forEach { (tabMode, label) ->
                        val active = mode == tabMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) CinovaGold.copy(alpha = 0.18f) else Color.Transparent)
                                .border(
                                    width = if (active) 1.dp else 0.dp,
                                    color = if (active) CinovaGold.copy(alpha = 0.55f) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    mode = tabMode
                                    onDismissBanner()
                                    password = ""
                                    confirmPassword = ""
                                }
                                .testTag("auth_tab_${tabMode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) CinovaGold else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (bannerMessage != null) {
                    val (text, isError) = bannerMessage
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isError) StatusRedContainer else Color(0xFF0C2B18),
                        border = BorderStroke(
                            1.dp,
                            if (isError) StatusRed.copy(alpha = 0.45f) else Color(0xFF22C55E).copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) Color(0xFFFFB4B4) else Color(0xFF86EFAC),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CinemaSurface,
                    border = BorderStroke(
                        1.dp,
                        if (mode == AuthPortalMode.ADMIN_LOGIN) CinovaAmber.copy(alpha = 0.55f) else CinemaBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedContent(targetState = mode, label = "auth_mode") { currentMode ->
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (currentMode == AuthPortalMode.ADMIN_LOGIN) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = CinovaGold,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isGoogleOwnerAdmin) "Admin Access Verified" else "Restricted Admin Sign-In",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CinovaGoldSoft
                                        )
                                    }
                                    if (!isGoogleOwnerAdmin) {
                                        Text(
                                            text = "Requires the verified owner Google account for cloud admin permissions.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextTertiary
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it.trimStart() },
                                label = { Text(if (currentMode == AuthPortalMode.ADMIN_LOGIN) "Admin Username" else "Username") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next,
                                ),
                                singleLine = true,
                                colors = cinovaTextFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_username_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPassword = !showPassword },
                                        modifier = Modifier.testTag("toggle_password_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password",
                                            tint = TextSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (currentMode == AuthPortalMode.REGISTER) ImeAction.Next else ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (!isBusy && currentMode != AuthPortalMode.REGISTER) {
                                            onLogin(username, password)
                                        }
                                    }
                                ),
                                singleLine = true,
                                colors = cinovaTextFieldColors(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )

                            if (currentMode == AuthPortalMode.REGISTER) {
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it },
                                    label = { Text("Confirm Password") },
                                    leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showConfirm = !showConfirm },
                                            modifier = Modifier.testTag("toggle_confirm_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (showConfirm) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showConfirm) "Hide confirm password" else "Show confirm password",
                                                tint = TextSecondary
                                            )
                                        }
                                    },
                                    visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!isBusy) {
                                                onRegister(username.trim(), password, confirmPassword) {
                                                    mode = AuthPortalMode.USER_LOGIN
                                                    password = ""
                                                    confirmPassword = ""
                                                }
                                            }
                                        }
                                    ),
                                    singleLine = true,
                                    colors = cinovaTextFieldColors(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_confirm_input")
                                )
                                Text(
                                    text = "No email or phone required. Username must be 3–32 letters, numbers, or underscores.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextTertiary
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            if (isBusy) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = CinovaGold, modifier = Modifier.size(28.dp))
                                }
                            } else {
                                CinovaGradientButton(
                                    text = when (currentMode) {
                                        AuthPortalMode.USER_LOGIN -> "Log In"
                                        AuthPortalMode.REGISTER -> "Create Account"
                                        AuthPortalMode.ADMIN_LOGIN -> "Enter Admin Dashboard"
                                    },
                                    onClick = {
                                        when (currentMode) {
                                            AuthPortalMode.USER_LOGIN, AuthPortalMode.ADMIN_LOGIN -> onLogin(username.trim(), password)
                                            AuthPortalMode.REGISTER -> onRegister(username.trim(), password, confirmPassword) {
                                                mode = AuthPortalMode.USER_LOGIN
                                                password = ""
                                                confirmPassword = ""
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "auth_submit_button"
                                )
                            }

                            if (currentMode == AuthPortalMode.USER_LOGIN) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("New to Cinova?", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    TextButton(
                                        onClick = {
                                            mode = AuthPortalMode.REGISTER
                                            password = ""
                                            confirmPassword = ""
                                        },
                                        modifier = Modifier.testTag("go_to_register_button")
                                    ) {
                                        Text("Register", color = CinovaGold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else if (currentMode == AuthPortalMode.REGISTER) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Already registered?", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    TextButton(
                                        onClick = {
                                            mode = AuthPortalMode.USER_LOGIN
                                            password = ""
                                            confirmPassword = ""
                                        },
                                        modifier = Modifier.testTag("go_to_login_button")
                                    ) {
                                        Text("Log In", color = CinovaGold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onSwitchGoogleAccount,
                    border = BorderStroke(1.dp, CinemaBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("switch_google_account_button")
                ) {
                    Text("Switch Cloud Google Account", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
            }
        }
    }
}


@Composable
fun cinovaTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CinovaGold,
    unfocusedBorderColor = CinemaBorder,
    focusedLabelColor = CinovaGold,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLeadingIconColor = CinovaGold,
    unfocusedLeadingIconColor = TextSecondary,
    cursorColor = CinovaGold,
    focusedContainerColor = CinemaSurfaceHigh,
    unfocusedContainerColor = CinemaSurfaceHigh,
)
