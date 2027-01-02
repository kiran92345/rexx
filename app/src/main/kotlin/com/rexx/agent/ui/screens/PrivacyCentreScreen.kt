package com.rexx.agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.rexx.agent.core.designsystem.components.RexxNeuCard
import com.rexx.agent.core.designsystem.theme.RexxThemeDefaults
import com.rexx.agent.core.model.PermissionItemState
import com.rexx.agent.core.privacy.PrivacyBlocklist
import com.rexx.agent.ui.components.ConfirmDeleteDialog
import com.rexx.agent.ui.components.RexxScreenBackground
import com.rexx.agent.ui.components.RexxTopHeader

@Composable
fun PrivacyCentreScreen(
    permissions: List<PermissionItemState>,
    userEmail: String,
    isSignedIn: Boolean,
    authProviderId: String,
    requiresReauthForDeletion: Boolean,
    exportedJsonPreview: String?,
    onExportData: () -> Unit,
    onDismissExport: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthAndDelete: (String) -> Unit,
    onReauthGoogleAndDelete: () -> Unit,
    onDismissReauth: () -> Unit,
    onSignOut: () -> Unit,
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var showBlockedApps by remember { mutableStateOf(false) }
    var blockedQuery by remember { mutableStateOf("") }
    val ext = RexxThemeDefaults.colors
    val context = LocalContext.current
    val blockedPackageList = remember { PrivacyBlocklist.blockedPackages.sorted() }
    val filteredBlocked = remember(blockedQuery, blockedPackageList) {
        val q = blockedQuery.trim().lowercase()
        if (q.isEmpty()) blockedPackageList
        else blockedPackageList.filter { pkg ->
            pkg.lowercase().contains(q) || friendlyBlockedName(pkg).lowercase().contains(q)
        }
    }

    RexxScreenBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            RexxTopHeader(
                title = "Privacy centre",
                subtitle = "Hard blocks enforced in code • Zero audio stored",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Shield, null, tint = ext.accentPrimary)
                                Text("Speech & AI data disclosures", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "• Spoken commands are transcribed in the cloud (Gemini primary, Groq Whisper fallback) with automatic language detection; audio is never stored by REXX.\n" +
                                    "• Unmatched command text sent to Gemini API free tier may be used by Google to improve its products.\n" +
                                    "• Phone numbers, message bodies, screen content, and contacts are never sent to AI.\n" +
                                    "• Audio is processed in memory and never saved to disk.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Active permissions", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${permissions.count { it.granted }} of ${permissions.size} enabled",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                            }
                            TextButton(onClick = onOpenPermissions) {
                                Text("Manage")
                            }
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hard-blocked apps",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${blockedPackageList.size} banking, UPI & security apps protected",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.textSecondary
                                    )
                                }
                                TextButton(onClick = { showBlockedApps = !showBlockedApps }) {
                                    Text(if (showBlockedApps) "Hide" else "Show")
                                }
                            }
                            if (showBlockedApps) {
                                OutlinedTextField(
                                    value = blockedQuery,
                                    onValueChange = { blockedQuery = it },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = ext.textSecondary) },
                                    trailingIcon = {
                                        if (blockedQuery.isNotEmpty()) {
                                            IconButton(onClick = { blockedQuery = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    placeholder = { Text("Filter blocked apps…", color = ext.textSecondary) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (showBlockedApps) {
                    items(filteredBlocked, key = { it }) { pkg ->
                        RexxNeuCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, elevation = 3.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(friendlyBlockedName(pkg), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        pkg,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    RexxNeuCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Your data & account", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Signed in as: $userEmail",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                            OutlinedButton(
                                onClick = onExportData,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, null)
                                Text("  Export my settings & routines (JSON)")
                            }
                            if (isSignedIn) {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Sign out")
                                }
                            }
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Rounded.DeleteForever, null)
                                Text("  Delete account & data")
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = "Delete your REXX account?",
            message = "This permanently deletes your cloud settings, routines, and authentication account, and clears all on-device data.",
            onConfirm = {
                confirmDelete = false
                onDeleteAccount()
            },
            onDismiss = { confirmDelete = false }
        )
    }

    if (requiresReauthForDeletion) {
        val isGoogle = authProviderId == "google.com"
        val passwordState = rememberTextFieldState()
        var reauthError by remember { mutableStateOf<String?>(null) }
        val passwordText = passwordState.text.toString()
        AlertDialog(
            onDismissRequest = onDismissReauth,
            title = { Text(if (isGoogle) "Re-verify with Google" else "Confirm password to delete") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isGoogle) {
                        Text("For security, confirm your Google account before deleting your account and data.")
                    } else {
                        Text("For security, re-enter your password before deleting your account.")
                        OutlinedSecureTextField(
                            state = passwordState,
                            label = { Text("Password") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (reauthError != null) {
                            Text(
                                text = reauthError.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isGoogle) {
                            onReauthGoogleAndDelete()
                        } else if (passwordText.isBlank()) {
                            reauthError = "Enter your password to continue."
                        } else {
                            reauthError = null
                            onReauthAndDelete(passwordText)
                        }
                    },
                    enabled = isGoogle || passwordText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (isGoogle) "Verify & delete" else "Confirm delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReauth) {
                    Text("Cancel")
                }
            }
        )
    }

    if (exportedJsonPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissExport,
            title = { Text("Data export (JSON)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = exportedJsonPreview,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "REXX settings and routines export")
                            putExtra(Intent.EXTRA_TEXT, exportedJsonPreview)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share REXX data export"))
                        }
                    }
                ) {
                    Text("Share JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExport) {
                    Text("Close")
                }
            }
        )
    }
}

private fun friendlyBlockedName(pkg: String): String = when {
    pkg.contains("nbu.paisa") -> "Google Pay (UPI / Payments)"
    pkg.contains("phonepe") -> "PhonePe (UPI / Payments)"
    pkg.contains("paytm") -> "Paytm (UPI / Banking)"
    pkg.contains("npci.upiapp") -> "BHIM (UPI)"
    pkg.contains("dreamplug") -> "CRED (Payments)"
    pkg.contains("amazon.mShop") -> "Amazon / Amazon Pay"
    pkg.contains("sbi") -> "SBI Banking"
    pkg.contains("hdfc") -> "HDFC Bank"
    pkg.contains("icici") -> "ICICI iMobile"
    pkg.contains("axis") -> "Axis Mobile"
    pkg.contains("kotak") || pkg.contains("kbank") -> "Kotak Bank"
    pkg.contains("bitwarden") -> "Bitwarden (Password manager)"
    pkg.contains("onepassword") -> "1Password (Password manager)"
    pkg.contains("lastpass") -> "LastPass (Password manager)"
    pkg.contains("dashlane") -> "Dashlane (Password manager)"
    pkg.contains("keepass") -> "KeePass (Password manager)"
    pkg.contains("authenticator") || pkg.contains("authy") || pkg.contains("freeotp") || pkg.contains("duosecurity") -> "2FA / Authenticator"
    pkg.contains("packageinstaller") -> "Package Installer"
    pkg.contains("vending") -> "Google Play Store"
    else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
}
