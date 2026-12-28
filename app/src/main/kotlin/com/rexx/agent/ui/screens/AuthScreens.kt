package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rexx.agent.core.data.CloudBackendStatus
import com.rexx.agent.core.designsystem.components.RexxNeuButton
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun SignInScreen(
    backendStatus: CloudBackendStatus,
    isBusy: Boolean,
    authError: String?,
    onClearError: () -> Unit,
    onSignInEmail: (String, String) -> Unit,
    onSignInGoogle: () -> Unit,
    onContinueOffline: () -> Unit,
    onGoToSignUp: () -> Unit,
    onGoToForgot: () -> Unit,
    onBack: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    val passwordState = rememberTextFieldState()
    var localError by remember { mutableStateOf<String?>(null) }
    val ext = RexxThemeDefaults.colors

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
        ) {
            RexxTopHeader(
                title = "Sign in to REXX",
                subtitle = if (backendStatus == CloudBackendStatus.CONNECTED) {
                    "Firebase Authentication connected"
                } else {
                    "Add app/google-services.json to enable cloud auth"
                },
                onBack = onBack
            )
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null; onClearError() },
                            label = { Text("Email") },
                            leadingIcon = { Icon(Icons.Rounded.Email, null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedSecureTextField(
                            state = passwordState,
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val shownError = localError ?: authError
                        if (shownError != null) {
                            Text(
                                text = shownError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        RexxNeuButton(
                            onClick = {
                                val password = passwordState.text.toString()
                                if (email.isBlank() || !email.contains("@")) {
                                    localError = "Enter a valid email address."
                                } else if (password.length < 6) {
                                    localError = "Password must be at least 6 characters."
                                } else {
                                    onSignInEmail(email.trim(), password)
                                    passwordState.edit { replace(0, length, "") }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentPadding = PaddingValues(vertical = 14.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text(
                                    "Sign in",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onSignInGoogle,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AccountCircle, null)
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text("Continue with Google (Credential Manager)")
                        }
                        if (backendStatus == CloudBackendStatus.NOT_CONFIGURED) {
                            TextButton(
                                onClick = onContinueOffline,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Continue offline on this device", color = ext.accentWarm)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onGoToForgot) {
                        Text("Forgot password?", color = ext.accentWarm)
                    }
                    TextButton(onClick = onGoToSignUp) {
                        Text("Create account", color = ext.accentPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun SignUpScreen(
    isBusy: Boolean,
    authError: String?,
    onClearError: () -> Unit,
    onSignUp: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    val passwordState = rememberTextFieldState()
    var localError by remember { mutableStateOf<String?>(null) }

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
        ) {
            RexxTopHeader(
                title = "Create account",
                subtitle = "Firebase Spark free plan — zero credit card required",
                onBack = onBack
            )
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; localError = null; onClearError() },
                            label = { Text("Display name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; localError = null; onClearError() },
                            label = { Text("Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedSecureTextField(
                            state = passwordState,
                            label = { Text("Password (min 6 chars)") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val shownError = localError ?: authError
                        if (shownError != null) {
                            Text(
                                text = shownError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        RexxNeuButton(
                            onClick = {
                                val password = passwordState.text.toString()
                                when {
                                    name.isBlank() -> localError = "Enter your name."
                                    !email.contains("@") -> localError = "Enter a valid email address."
                                    password.length < 6 -> localError = "Use at least 6 characters."
                                    else -> {
                                        onSignUp(name.trim(), email.trim(), password)
                                        passwordState.edit { replace(0, length, "") }
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.primary
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text(
                                    "Create account & verify email",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Notice: Device speech recognition may use your device's speech provider. Unmatched fallback commands sent to Gemini free tier may be used by Google to improve its products (with phone numbers & messages redacted).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RexxThemeDefaults.colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordScreen(
    isBusy: Boolean,
    authError: String?,
    onSentReset: (String) -> Unit,
    onBack: () -> Unit
) {
    val emailState = rememberTextFieldState()
    val email = emailState.text.toString()

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
        ) {
            RexxTopHeader(
                title = "Reset password",
                subtitle = "Receive a secure Firebase password reset email",
                onBack = onBack
            )
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            state = emailState,
                            label = { Text("Account email") },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (authError != null) {
                            Text(
                                text = authError,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        RexxNeuButton(
                            onClick = { onSentReset(email.trim()) },
                            enabled = !isBusy && email.contains("@"),
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                "Send reset link",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmailVerificationScreen(
    email: String,
    isVerified: Boolean,
    onCheckVerified: () -> Unit,
    onResendEmail: () -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
        ) {
            RexxTopHeader(title = "Verify your email", onBack = onBack)
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.MarkEmailRead,
                    contentDescription = null,
                    tint = RexxThemeDefaults.colors.accentPrimary,
                    modifier = Modifier.padding(top = 12.dp)
                )
                RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isVerified) "Email verified" else "Check your inbox",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Account: $email\nOpen the verification link sent by Firebase, then tap below to refresh.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RexxThemeDefaults.colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (!isVerified) {
                            OutlinedButton(
                                onClick = onCheckVerified,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("I've verified my email")
                            }
                            TextButton(
                                onClick = onResendEmail,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Resend verification email")
                            }
                        }
                        RexxNeuButton(
                            onClick = onContinue,
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                "Continue to permissions",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
